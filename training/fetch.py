"""Download the public datasets listed in sources.json into training/data/raw/<id>/.

Nothing is downloaded unless you pass --yes, so running this by accident is harmless.

    python training/fetch.py            # list what would be downloaded
    python training/fetch.py --yes      # download
"""
import hashlib
import json
import sys
import urllib.request
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
RAW = HERE / "data" / "raw"
MAX_BYTES = 50 * 1024 * 1024


def safe_extract(zf: zipfile.ZipFile, dest: Path) -> None:
    for member in zf.infolist():
        target = (dest / member.filename).resolve()
        if not str(target).startswith(str(dest.resolve())):
            raise RuntimeError(f"Refusing to extract outside {dest}: {member.filename}")
    zf.extractall(dest)


def main() -> None:
    sources = json.loads((HERE / "sources.json").read_text(encoding="utf-8"))["sources"]
    go = "--yes" in sys.argv
    for s in sources:
        print(f"- {s['id']}: {s['name']}\n  {s['url']} ({s['licence']}, {s['approx_size']})")
        if not go:
            continue
        dest = RAW / s["id"]
        dest.mkdir(parents=True, exist_ok=True)
        req = urllib.request.Request(s["url"], headers={"User-Agent": "scout-training/1.0"})
        with urllib.request.urlopen(req, timeout=60) as r:
            data = r.read(MAX_BYTES + 1)
        if len(data) > MAX_BYTES:
            raise RuntimeError(f"{s['id']} is larger than {MAX_BYTES} bytes; not saving it")
        name = s["url"].rsplit("/", 1)[-1]
        (dest / name).write_bytes(data)
        print(f"  saved {len(data)} bytes, sha256 {hashlib.sha256(data).hexdigest()}")
        if name.endswith(".zip"):
            with zipfile.ZipFile(dest / name) as zf:
                safe_extract(zf, dest)
    if not go:
        print("\nNothing downloaded. Run again with --yes to download these.")


if __name__ == "__main__":
    main()
