"""Scout's M6 training pipeline: one command from labelled messages to model.json and EVAL.md.

    python training/pipeline.py              # train, check, evaluate into training/out/
    python training/pipeline.py --report     # also copy EVAL.md to the repo root
    python training/pipeline.py --install    # also copy the model into the app, if it passes the ship check

Plain Python 3.10+, no packages. Steps:

1. Collect labelled messages: the hand-written fixtures and Daily Walk scenarios in this repo,
   plus any public datasets fetch.py downloaded into data/raw/.
2. Split. Repo messages always go to training, because the rules were tuned on them and would
   score unfairly well. Public data is grouped with MinHash so near-copies of one message (the
   same scam with a different name or number) land on the same side, then 80/20 by group.
3. Features: every message goes through `engine-cli --jsonl`, the same Kotlin engine the app
   runs, so the model learns from exactly the red flags the app finds.
4. Train a logistic regression with every weight kept at zero or above: another red flag can
   never make a message look safer.
5. Check that the Kotlin engine with the new model gives the same scores as Python.
6. Write EVAL.md: the hand-tuned baseline and the trained model, side by side, on held-out data.
"""
from __future__ import annotations

import csv
import json
import math
import random
import re
import shutil
import subprocess
import sys
import zlib
from dataclasses import dataclass, field
from datetime import date
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
RAW = HERE / "data" / "raw"
OUT = HERE / "out"
CLI = ROOT / "engine-cli" / "build" / "install" / "scout-engine" / "bin" / ("scout-engine.bat" if sys.platform == "win32" else "scout-engine")
INSTALL_TO = ROOT / "engine" / "src" / "main" / "resources" / "scout-model.json"
# The published rule pack: the app installs it once downloaded, so every verdict here includes it.
RULES = ROOT / "rules" / "rules.json"

SCAM_THRESHOLD = 0.80
CAREFUL_THRESHOLD = 0.35
# A message with no red flags must score what it scores today (about 5%, "No red flags"). Without this
# cap, class balancing pushes the bias up until every message gets "Be careful".
MAX_BIAS = -3.0
COMBOS = ["x:pretend+pay", "x:pressure+pay|link", "x:pretend+link", "x:pretend+pressure", "x:3groups"]


@dataclass
class Row:
    id: str
    text: str
    label: int  # 1 = scam or spam, 0 = real
    source: str
    split: str = "train"
    kind: str = ""  # the dataset's own scam type, where it has one
    flags: list[str] = field(default_factory=list)
    links: int = 0
    base_verdict: str = ""
    base_score: float = 0.0
    model_verdict: str = ""
    model_score: float = 0.0
    override: bool = False


# ---------- 1. Collect ----------

def kotlin_unescape(s: str) -> str:
    return re.sub(r"\\(.)", lambda m: {"n": "\n", "t": "\t"}.get(m.group(1), m.group(1)), s)


def repo_rows() -> list[Row]:
    rows: list[Row] = []
    fixtures = (ROOT / "engine/src/test/kotlin/io/github/danielguillaumont/scout/engine/FixtureTest.kt").read_text(encoding="utf-8")
    for i, m in enumerate(re.finditer(r'Case\(\s*"((?:[^"\\]|\\.)*)"\s*,\s*(LIKELY_SCAM|BE_CAREFUL|NO_RED_FLAGS)', fixtures)):
        if m.group(2) == "BE_CAREFUL":
            continue  # "check first" isn't a yes/no label
        rows.append(Row(f"fx{i:03d}", kotlin_unescape(m.group(1)), 1 if m.group(2) == "LIKELY_SCAM" else 0, "repo:fixtures"))
    walk = json.loads((ROOT / "content/walk/scenarios.json").read_text(encoding="utf-8"))["scenarios"]
    for s in walk:
        if s["answer"] in ("SCAM", "REAL"):
            rows.append(Row(s["id"], s["text"], 1 if s["answer"] == "SCAM" else 0, "repo:walk"))
    return rows


def public_rows() -> list[Row]:
    rows: list[Row] = []
    sources = json.loads((HERE / "sources.json").read_text(encoding="utf-8"))["sources"]
    for s in sources:
        path = RAW / s["id"] / s["file"]
        if not path.exists():
            continue
        if s["format"] == "tsv-ham-spam":
            for i, line in enumerate(path.read_text(encoding="utf-8", errors="replace").splitlines()):
                tag, _, text = line.partition("\t")
                if tag in ("ham", "spam") and text.strip():
                    rows.append(Row(f"{s['id']}-{i:05d}", text.strip(), 1 if tag == "spam" else 0, s["id"]))
        elif s["format"] == "csv-imc25":
            with path.open(encoding="utf-8", newline="") as f:
                for i, rec in enumerate(csv.DictReader(f)):
                    kind = rec["scam_type"].strip()
                    # English only. "spam" is marketing, which Scout isn't meant to call a scam.
                    if rec["language"] != "English" or kind in ("", "spam"):
                        continue
                    text = fill_placeholders(rec["text"], rec["url_shortener"].strip(), i)
                    if len(re.sub(r"[^a-z]", "", text.lower())) >= 15:
                        rows.append(Row(f"{s['id']}-{i:05d}", text, 1, s["id"], kind=kind))
        else:
            raise SystemExit(f"Unknown format {s['format']} for {s['id']}")
    return rows


# The IMC'25 texts had links, numbers and names swapped for tags such as <URL>. Fill them in with
# ordinary, harmless values so the engine sees a normal message and gets no hint from the filling:
# a plain .com website (or the link shortener the dataset recorded), a made-up phone number, a name.
PLACEHOLDERS = {
    "<PHONE_NUMBER>": "416-555-0142",
    "<NAMED_ENTITY>": "Sam",
    "<DATE_TIME>": "May 12",
    "<LOCATION>": "Toronto",
    "<EMAIL_ADDRESS>": "help@example.com",
    "<NRP>": "Canadian",
    "<IP_ADDRESS>": "192.0.2.10",
}


def fill_placeholders(text: str, shortener: str, i: int) -> str:
    host = shortener if re.fullmatch(r"[a-z0-9.-]+\.[a-z]{2,}", shortener) else "example.com"
    text = text.replace("<URL>", f" https://{host}/r{i:05d} ")
    for tag, value in PLACEHOLDERS.items():
        text = text.replace(tag, value)
    # The rest are numbers the anonymiser mistook for IDs (licences, accounts, NHS numbers).
    text = re.sub(r"<[A-Z_]+>", "4417230", text)
    return re.sub(r"[ \t]+", " ", text).strip()


def norm(text: str) -> str:
    return re.sub(r"\s+", " ", re.sub(r"\d", "0", text.lower())).strip()


def dedupe(rows: list[Row]) -> tuple[list[Row], int, int]:
    """Drops exact repeats, and both copies of a text labelled both ways."""
    by_text: dict[str, list[Row]] = {}
    for r in rows:
        by_text.setdefault(norm(r.text), []).append(r)
    kept, dupes, conflicts = [], 0, 0
    for group in by_text.values():
        if len({r.label for r in group}) > 1:
            conflicts += len(group)
            continue
        # Prefer the repo copy so a repo message never sneaks into the test set.
        group.sort(key=lambda r: (not r.source.startswith("repo"), r.id))
        kept.append(group[0])
        dupes += len(group) - 1
    return kept, dupes, conflicts


# ---------- 2. Split with MinHash ----------

PERMS = 32
BANDS = 8
P = (1 << 31) - 1


def minhash(text: str, params: list[tuple[int, int]]) -> list[int]:
    t = norm(text)
    shingles = {zlib.crc32(t[i:i + 5].encode()) for i in range(max(1, len(t) - 4))}
    return [min((a * x + b) % P for x in shingles) for a, b in params]


def split(rows: list[Row]) -> int:
    public = [r for r in rows if not r.source.startswith("repo")]
    rng = random.Random(42)
    params = [(rng.randrange(1, P), rng.randrange(0, P)) for _ in range(PERMS)]
    sigs = {r.id: minhash(r.text, params) for r in public}
    parent = {r.id: r.id for r in public}

    def find(x: str) -> str:
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    per = PERMS // BANDS
    for b in range(BANDS):
        buckets: dict[tuple, list[str]] = {}
        for r in public:
            buckets.setdefault(tuple(sigs[r.id][b * per:(b + 1) * per]), []).append(r.id)
        for ids in buckets.values():
            for other in ids[1:]:
                same = sum(x == y for x, y in zip(sigs[ids[0]], sigs[other])) / PERMS
                if same >= 0.7:
                    parent[find(other)] = find(ids[0])
    groups = {find(r.id) for r in public}
    for r in rows:
        if r.source.startswith("repo"):
            r.split = "train"
        else:
            r.split = "test" if zlib.crc32(find(r.id).encode()) % 5 == 0 else "train"
    return len(groups)


# ---------- 3. Features from the Kotlin engine ----------

def run_cli(rows: list[Row], model: Path | None = None) -> list[dict]:
    if not CLI.exists():
        raise SystemExit("Build the CLI first: ./gradlew :engine-cli:installDist")
    args = [str(CLI), "--rules", str(RULES)] + (["--model", str(model)] if model else []) + ["--jsonl"]
    payload = "\n".join(json.dumps({"id": r.id, "text": r.text}) for r in rows) + "\n"
    out = subprocess.run(args, input=payload, capture_output=True, text=True, encoding="utf-8")
    if out.returncode != 0:
        hint = " (the engine needs Java 17 or newer: set JAVA_HOME)" if "UnsupportedClassVersion" in out.stderr else ""
        raise SystemExit(f"engine-cli failed{hint}:\n{out.stderr[-2000:]}")
    results = [json.loads(line) for line in out.stdout.splitlines() if line.strip()]
    if [x["id"] for x in results] != [r.id for r in rows]:
        raise SystemExit("engine-cli returned rows out of order")
    return results


def features(flags: list[str], has_link: bool) -> list[str]:
    """Must match ModelFeatures.of() in LearnedScorer.kt."""
    s = set(flags)
    pressure = any(f.startswith("PR") for f in s)
    pretend = any(f.startswith("PT") for f in s)
    pay = any(f.startswith("PY") for f in s)
    phony = any(f.startswith("PL") for f in s)
    out = sorted(s)
    if pretend and pay:
        out.append(COMBOS[0])
    if pressure and (pay or has_link):
        out.append(COMBOS[1])
    if pretend and (has_link or phony):
        out.append(COMBOS[2])
    if pretend and pressure:
        out.append(COMBOS[3])
    if sum([pressure, pretend, pay, phony]) >= 3:
        out.append(COMBOS[4])
    return out


# ---------- 4. Train ----------

def sigmoid(z: float) -> float:
    return 1 / (1 + math.exp(-z)) if z >= 0 else math.exp(z) / (1 + math.exp(z))


def train(rows: list[Row], names: list[str], l2: float = 0.01, steps: int = 3000, lr: float = 0.5) -> tuple[float, dict[str, float]]:
    """Projected gradient descent on the mean log loss, weights kept >= 0, bias kept <= MAX_BIAS.
    Classes are balanced."""
    index = {n: i for i, n in enumerate(names)}
    xs = [[index[f] for f in features(r.flags, r.links > 0) if f in index] for r in rows]
    ys = [r.label for r in rows]
    pos = max(1, sum(ys))
    neg = max(1, len(ys) - pos)
    sw = [len(ys) / (2 * pos) if y else len(ys) / (2 * neg) for y in ys]
    w = [0.0] * len(names)
    b = 0.0
    n = len(rows)
    for _ in range(steps):
        gw = [0.0] * len(names)
        gb = 0.0
        for x, y, s in zip(xs, ys, sw):
            err = (sigmoid(b + sum(w[i] for i in x)) - y) * s
            gb += err
            for i in x:
                gw[i] += err
        b = min(MAX_BIAS, b - lr * gb / n)
        for i in range(len(w)):
            w[i] = max(0.0, w[i] - lr * (gw[i] / n + l2 * w[i]))
    return b, {names[i]: round(w[i], 6) for i in range(len(w)) if w[i] > 0}


# ---------- 6. Evaluate ----------

@dataclass
class Metrics:
    tp: int = 0
    fp: int = 0
    fn: int = 0
    tn: int = 0

    def add(self, predicted: bool, actual: bool) -> None:
        if predicted and actual:
            self.tp += 1
        elif predicted:
            self.fp += 1
        elif actual:
            self.fn += 1
        else:
            self.tn += 1

    @staticmethod
    def pct(a: int, b: int) -> str:
        return f"{100 * a / b:.1f}%" if b else "n/a"

    def row(self, label: str) -> str:
        return (f"| {label} | {self.pct(self.tp, self.tp + self.fp)} | {self.pct(self.tp, self.tp + self.fn)} | "
                f"{self.pct(self.fp, self.fp + self.tn)} | {self.tp} / {self.fp} / {self.fn} / {self.tn} |")


def metrics(rows: list[Row], verdict_of, strict: bool) -> Metrics:
    m = Metrics()
    for r in rows:
        v = verdict_of(r)
        m.add(v == "LIKELY_SCAM" if strict else v in ("LIKELY_SCAM", "BE_CAREFUL"), r.label == 1)
    return m


def table(rows: list[Row]) -> str:
    head = "| Scorer | Precision | Recall | False alarms | TP / FP / FN / TN |\n|---|---|---|---|---|"
    lines = [head]
    for label, fn in (("Hand-tuned (heuristic-v1)", lambda r: r.base_verdict), ("Trained model", lambda r: r.model_verdict)):
        lines.append(metrics(rows, fn, True).row(f"{label}: Likely scam"))
        lines.append(metrics(rows, fn, False).row(f"{label}: Likely scam or Be careful"))
    return "\n".join(lines)


def ship_check(rows: list[Row]) -> tuple[bool, list[str]]:
    """The trained model replaces the hand-tuned one only if it is at least as good everywhere and
    better somewhere, on held-out data."""
    test = [r for r in rows if r.split == "test"]
    dev = [r for r in rows if r.source.startswith("repo")]
    if not test:
        return False, ["No held-out data, so there is nothing fair to compare on."]
    reasons, better = [], False
    for set_name, rs in (("held-out", test), ("development", dev)):
        for strict, level in ((True, "Likely scam"), (False, "Likely scam or Be careful")):
            b = metrics(rs, lambda r: r.base_verdict, strict)
            m = metrics(rs, lambda r: r.model_verdict, strict)
            if m.tp < b.tp:
                reasons.append(f"Catches fewer scams on the {set_name} set at \"{level}\" ({m.tp} vs {b.tp}).")
            if m.fp > b.fp:
                reasons.append(f"More false alarms on the {set_name} set at \"{level}\" ({m.fp} vs {b.fp}).")
            if set_name == "held-out" and (m.tp > b.tp or m.fp < b.fp):
                better = True
    if not reasons and not better:
        reasons.append("No better than the hand-tuned scorer on held-out data.")
    return not reasons, reasons


def write_eval(rows, model, stats, parity) -> Path:
    test = [r for r in rows if r.split == "test"]
    dev = [r for r in rows if r.source.startswith("repo")]
    by_source: dict[str, list[Row]] = {}
    for r in rows:
        by_source.setdefault(r.source, []).append(r)
    src_lines = "\n".join(
        f"| {s} | {len(rs)} | {sum(r.label for r in rs)} | {sum(1 - r.label for r in rs)} | {sum(r.split == 'test' for r in rs)} |"
        for s, rs in sorted(by_source.items())
    )
    sources = json.loads((HERE / "sources.json").read_text(encoding="utf-8"))["sources"]
    cites = "\n".join(f"- `{s['id']}`: {s['cite']} Licence: {s['licence']}." for s in sources if s["id"] in by_source)
    weights = sorted(model["weights"].items(), key=lambda kv: -kv[1])
    weight_lines = "\n".join(f"| `{k}` | {v:.2f} |" for k, v in weights[:20]) or "| (none) | |"
    ok, reasons = ship_check(rows)
    decision = ("**Ship.** The trained model is at least as good as the hand-tuned scorer everywhere, "
                "and better on held-out data." if ok else
                "**Don't ship.** The app keeps the hand-tuned scorer, because the trained model:\n\n"
                + "\n".join(f"- {x}" for x in reasons))
    kinds: dict[str, list[Row]] = {}
    for r in test:
        if r.kind:
            kinds.setdefault(r.kind, []).append(r)
    kind_lines = "\n".join(
        f"| {k} | {len(rs)} | {Metrics.pct(sum(r.base_verdict == 'LIKELY_SCAM' for r in rs), len(rs))} | "
        f"{Metrics.pct(sum(r.base_verdict != 'NO_RED_FLAGS' for r in rs), len(rs))} |"
        for k, rs in sorted(kinds.items(), key=lambda kv: -len(kv[1]))
    )
    recent_missed = [r for r in test if r.kind and r.base_verdict == "NO_RED_FLAGS"]
    lost_link = [r for r in recent_missed if "://" not in r.text and re.search(r"\b(click|tap|link|visit)\b", r.text, re.I)]
    kind_section = (
        "## Recent scams by type (held-out, hand-tuned scorer)\n\nThe dataset's own scam types. Recall only: every message here was reported as a scam.\n\n"
        "| Type | Messages | Likely scam | Likely scam or Be careful |\n|---|---|---|---|\n" + kind_lines + "\n\n"
        f"Of the {len(recent_missed)} recent scams with no red flags found, {len(lost_link)} ask you to click or visit a link "
        "that isn't in the report (cut off when it was reported or published). On a real phone the link would be there, "
        "and Scout's link checks would see it.\n\n"
        if kinds else ""
    )
    missed = [r for r in test if r.label == 1 and r.model_verdict == "NO_RED_FLAGS"][:8]
    missed_lines = "\n".join(f"- {r.text[:140]!r}" for r in missed) or "- (none)"
    test_parts = []
    for src in sorted({r.source for r in test}):
        rs = [r for r in test if r.source == src]
        name = next((s["name"] for s in sources if s["id"] == src), src)
        test_parts.append(f"### {name}\n\n**{len(rs)}** held-out messages, {sum(r.label for r in rs)} scam or spam.\n\n{table(rs)}")
    test_section = (
        "\n\n".join(test_parts)
        if test else
        "**No held-out data yet.** Download a public dataset first (`python training/fetch.py --yes`). "
        "Until then, the only numbers below are on the development set, which the rules were written against."
    )
    text = f"""# Scout detection: evaluation

_Generated by `training/pipeline.py` on {date.today().isoformat()}. Do not edit by hand._

## Ship decision

{decision}

## Held-out test set

{test_section}

- **Precision:** of the messages Scout flagged, how many were really scam or spam.
- **Recall:** of the real scam or spam messages, how many Scout flagged.
- **False alarms:** of the real, harmless messages, how many Scout flagged by mistake.

{kind_section}## Development set (optimistic)

The hand-written fixtures and Daily Walk scenarios: **{len(dev)}** messages. The rules were written
and tuned against these, so these numbers are an upper bound, not a promise.

{table(dev)}

## Data

| Source | Messages | Scam or spam | Real | In test set |
|---|---|---|---|---|
{src_lines}

- Exact repeats dropped: {stats['dupes']}. Messages labelled both ways (dropped): {stats['conflicts']}.
- Public messages fall into {stats['groups']} near-duplicate groups (MinHash, 5-character shingles,
  {PERMS} permutations, similarity 0.7 or more); each group is wholly in train or wholly in test.
- Repo messages are always in train.
- Labels are the dataset's own. A few are odd (a joke labelled spam); they're kept, not hand-fixed.
{cites}

## Model

- `{model['name']}`: logistic regression on {len(model['weights'])} non-zero features (the 52 red
  flags plus 5 combinations), class-balanced, L2 0.01, every weight 0 or more.
- Bias {model['bias']:.2f}, capped at {MAX_BIAS:.1f} so a message with no red flags stays "No red flags".
- Thresholds are the app's: Likely scam at {SCAM_THRESHOLD:.2f}, Be careful at {CAREFUL_THRESHOLD:.2f}.
- Every verdict includes the published rule pack (`rules/rules.json`, version {json.loads(RULES.read_text(encoding="utf-8"))["version"]}), as the app does
  once it has downloaded it. Its sightings (`RS` IDs) count toward the hand-tuned score; the
  trained model gives them no weight.
  "Always a scam" combinations still override the score.
- Kotlin and Python agree: largest score difference {parity:.2e} over {stats['parity_rows']} messages.

| Feature | Weight |
|---|---|
{weight_lines}

## Scam or spam the trained model missed (test set, first 8)

{missed_lines}

## Known gaps

- The recent scam set (`imc25-smishing`) is scam texts that people reported publicly, so it checks
  recall only; false alarms are checked on the real messages of the 2011 set and the repo fixtures.
  Its links, phone numbers and names were replaced with tags such as `<URL>` before publication. The
  pipeline fills them in with plain values (an ordinary `.com` website, or the link shortener the
  dataset recorded), so Scout's link checks (look-alike sites, odd web endings, brand names in the
  wrong place) almost never fire here. Recall on real texts, with real links, is higher.
- Many of its reports are Indian bank, KYC and phone-company texts. Some reports are real messages
  that the person mistook for a scam (a bill, a one-time code, a delivery update), and some are
  "wrong number" openers that only turn into scams later. Scout shouldn't flag those, so this set
  can never reach 100%.
- Only English messages are used; the "spam" type (marketing) is left out, as Scout isn't meant to
  call marketing a scam.
- The 2011 SMS data is from around 2011 and mostly UK. Most of its "spam" is marketing: ringtone
  clubs, chat lines, "text WIN to 80086" contests. Scout isn't built to flag those, and shouldn't call
  them scams, so recall on it understates recall on today's scams. Its scams don't look like CRA, toll
  or "Hi Mum" texts, and its UK phone numbers aren't recognised as phone numbers.
- What it is good for: its 4,500 real, everyday messages are a strong check on false alarms.
- Scout only scores the red flags it can name. A scam that uses none of the 52 gets the bias alone:
  that's deliberate (every verdict can be explained), and it's the main limit on recall.
"""
    path = OUT / "EVAL.md"
    path.write_text(text, encoding="utf-8")
    return path


# ---------- Main ----------

def main() -> None:
    OUT.mkdir(exist_ok=True)
    rows, dupes, conflicts = dedupe(repo_rows() + public_rows())
    groups = split(rows)
    print(f"{len(rows)} messages ({sum(r.label for r in rows)} scam or spam); {groups} public groups; "
          f"{sum(r.split == 'test' for r in rows)} in test")

    for r, f in zip(rows, run_cli(rows)):
        r.flags = [k for k, v in f["flags"].items() if v]
        r.links = f["links"]
        r.base_verdict = f["verdict"]
        r.base_score = f["score"]

    flag_ids = sorted(json.loads(json.dumps(run_cli(rows[:1])[0]["flags"])).keys())
    names = flag_ids + COMBOS
    bias, weights = train([r for r in rows if r.split == "train"], names)
    sources = sorted({r.source for r in rows if r.split == "train"})
    model = {
        "name": f"trained-{date.today().strftime('%Y%m%d')}",
        "bias": round(bias, 6),
        "weights": weights,
        "trainedOn": ", ".join(sources),
        "format": 1,
    }
    model_path = OUT / "scout-model.json"
    model_path.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")

    parity, checked = 0.0, 0
    for r, f in zip(rows, run_cli(rows, model_path)):
        r.model_verdict = f["verdict"]
        r.model_score = f["score"]
        r.override = f["override"]
        if not r.override and not f.get("capped"):
            z = model["bias"] + sum(model["weights"].get(x, 0.0) for x in features(r.flags, r.links > 0))
            parity = max(parity, abs(sigmoid(z) - f["score"]))
            checked += 1
    if parity > 1e-9:
        raise SystemExit(f"Kotlin and Python disagree (max difference {parity}); not writing EVAL.md")

    stats = {"dupes": dupes, "conflicts": conflicts, "groups": groups, "parity_rows": checked}
    path = write_eval(rows, model, stats, parity)
    print(f"Wrote {model_path.relative_to(ROOT)} and {path.relative_to(ROOT)}")

    ok, reasons = ship_check(rows)
    print("Ship check: " + ("passed" if ok else "failed\n  " + "\n  ".join(reasons)))
    if "--report" in sys.argv or "--install" in sys.argv:
        shutil.copy(path, ROOT / "EVAL.md")
        print("Copied EVAL.md to the repo root")
    if "--install" in sys.argv:
        if not ok:
            raise SystemExit("Not installing a model that failed the ship check.")
        shutil.copy(model_path, INSTALL_TO)
        print(f"Installed the model to {INSTALL_TO.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
