# Scout: product and build plan

> **Status:** v0.2, updated for the Scout brand. Nothing gets built until you sign off.
> **Brand, copy, ease-of-use rules and styling** live in [BRAND.md](BRAND.md), which wins if this file disagrees with it.
> **Platform:** Android, Kotlin, Jetpack Compose. A small Kotlin backend (`kennel`) arrives in M7.

---

## 1. The one-liner

**Scout is a scruffy rescue dog who sniffs out scams before they bite.** Share any text, screenshot, link or QR code with Scout and get a plain answer:
- **Likely scam**
- **Be careful**
- **No red flags found**

Scout shows you the red flags it found and what to do next, and can bring your person in before any money moves. *Let Scout sniff it first.*

## 2. The problem and who it's for

Scams now arrive by text, WhatsApp, marketplace chats, QR codes and forwarded screenshots, and reported losses are at record highs (the US FTC alone logged more than $12.5B in 2024).

The store is crowded with "Scam ___" AI checkers (ScamZero, ScamHunter, Scamly, Scam Scanner and others), so Scout can't win on "paste text, get an AI answer." It wins on five things the others don't put together:
1. **Ease of use** for non-technical people: two taps, five channels for every verdict, Simple mode.
2. **Scout:** a character people like and remember, whose reactions are the interface.
3. **Your Pack:** gets another person involved, which is what actually stops most scams.
4. **On-device and private by default**, with measured accuracy published in the repo.
5. **Teaching:** the 4 P's, the Daily Walk and the Field Guide, so users need the app less over time.

| Persona | Situation | What Scout does for them |
|---|---|---|
| **Rosa, 72** | "Hi Mum, new number" and "CRA final notice" texts; not confident with tech | Simple mode, Share → Check with Scout, "Read it to me", one-tap Call my person |
| **Jay, 23** | Job-offer scams, marketplace "overpayment" buyers, crypto DMs, parking-meter QR codes | QR checks before anything opens, link details, the Daily Walk streak |
| **Priya, 46** | The family's IT person, worried about her parents | Pack alerts with the red flags (never the message) when her dad's phone sees a likely scam |
| **Portfolio reviewer** | Reading your GitHub | `EVAL.md` with measured results, SSRF-safe link checking, end-to-end encrypted alerts, signed rule updates, threat model |

## 3. Comparison (my read, plus a Dec 2026 store search; verify before quoting)

| Product | Gap Scout fills |
|---|---|
| Google Messages / Android scam detection | Only Google's apps and selected devices. Doesn't explain why in a way that teaches. No family loop. |
| "Scam ___" AI checker apps | Mostly cloud AI chat with generic branding. No Pack, no learning, unclear accuracy. |
| Norton Genie, Trend Micro ScamCheck, Bitdefender Scamio | Big-brand cloud tools, not built around older or non-technical users, nothing playful. |

---

## 4. Brand summary (full detail in BRAND.md)

| | |
|---|---|
| **Name** | Scout. Store title: "Scout: Scam Checker" |
| **Tagline** | Let Scout sniff it first. |
| **Mascot** | A scruffy terrier mutt with a brown eye patch, one floppy ear and a blue collar tag. Poses: Sit, Sniff, Growl, Tilt, Wag, Point, Proud, Alert, Nap, Comfort |
| **Verdicts** | **Likely scam** (octagon, red, Growl) · **Be careful** (triangle, amber, Tilt) · **No red flags found** (circle, green, Wag). The app never says "safe." |
| **Lesson** | Every scam has the 4 P's: **Pressure, Pretending, Payment, Phony links** |
| **Feature names** | Your Pack, On Watch, Daily Walk, Biscuits, Field Guide, Rare sightings, How Scout knows, Simple mode |
| **Look** | Warm Biscuit Cream with Collar Blue; Nunito plus Atkinson Hyperlegible Next and Mono; rounded, paper-like, calm |
| **Ease of use** | The Grandma Rules: two taps to an answer, one main button per screen, 18sp body text, grade-6 copy, no setup needed |

---

## 5. The Field Guide: 52 red flags (13 for each P)

Detector key: **R** = text rules, **U** = link analysis on the phone, **M** = model, **D** = server check (`kennel`), **I** = image or QR.
The IDs are stable and used in code, tests and content.

### Pressure: rushing or scaring you
| ID | Red flag | Detector |
|---|---|---|
| PR01 | Ticking clock ("within 24 hours") | R |
| PR02 | Threats (arrest, lawsuit, suspension) | R |
| PR03 | Too good to be true (prize, refund) | R+M |
| PR04 | "Hi Mum, new number" | R |
| PR05 | Keep it secret | R |
| PR06 | Love bombing | M |
| PR07 | Guilt trip / sob story | M |
| PR08 | "Specially chosen" flattery | R+M |
| PR09 | Fake scarcity | R |
| PR10 | Embarrassment / sextortion bait | R |
| PR11 | Curiosity bait ("is this you?") | R |
| PR12 | Move to another app, or cut others off | R |
| PR13 | Friendly "wrong number" opener | M |

### Pretending: claiming to be someone you trust
| ID | Red flag | Detector |
|---|---|---|
| PT01 | Fake bank | R+U |
| PT02 | Fake tax agency (CRA / IRS) | R |
| PT03 | Fake courier (Canada Post / USPS / FedEx) | R+U |
| PT04 | Fake tech support | R |
| PT05 | Fake boss / CEO | R+M |
| PT06 | Fake family member | R |
| PT07 | Fake police / court | R |
| PT08 | Fake utility | R |
| PT09 | Fake subscription (Netflix, Amazon…) | R+U |
| PT10 | Fake phone carrier | R |
| PT11 | Fake recruiter / job offer | R+M |
| PT12 | Fake marketplace buyer | R+M |
| PT13 | Fake crypto platform / advisor | R |

### Payment: money that's hard to get back
| ID | Red flag | Detector |
|---|---|---|
| PY01 | Gift cards | R |
| PY02 | Crypto / Bitcoin ATM | R |
| PY03 | Wire transfer | R |
| PY04 | Instant transfer to a stranger (Interac e-Transfer / Zelle) | R |
| PY05 | Overpayment refund | R+M |
| PY06 | "Small fee to release" | R |
| PY07 | Remote access to "fix a refund" | R |
| PY08 | Pay now, get reimbursed later | M |
| PY09 | Guaranteed returns | R |
| PY10 | Pay to start a job | R+M |
| PY11 | Unpaid toll or fine | R+U |
| PY12 | Asks for your verification code | R |
| PY13 | "Move it to a safe account" | R |

### Phony links: links and tech tricks
| ID | Red flag | Detector |
|---|---|---|
| PL01 | Look-alike domain | U |
| PL02 | Shortened / hidden link | U+D |
| PL03 | Brand-new domain (under 30 days old) | D |
| PL04 | Disguised letters (punycode, homoglyphs) | U |
| PL05 | Brand name in the wrong part of the link | U |
| PL06 | Unusual domain ending | U |
| PL07 | Link text doesn't match where it goes | U |
| PL08 | Redirect maze (3 or more hops) | D |
| PL09 | Login or card form on a new site | D |
| PL10 | "Install this app" / APK / remote access | R+U |
| PL11 | QR code that leads to a login or payment page | I+U |
| PL12 | Hidden characters (zero-width) | R |
| PL13 | Raw IP address instead of a name | U |

**Rare sightings** (new scam types each month) get IDs starting with `RS`, delivered through signed rule packs.

---

## 6. Features

### F1. Check something: getting a message in
- **Share sheet ("Check with Scout"):** `text/plain` and `image/*`.
- **Paste and check:** a card on the home screen that appears when the clipboard has text. The clipboard is only read while Scout is open.
- **Screenshot:** the system photo picker, so no storage permission.
- **QR code:** the Google code scanner, which needs no camera permission; gallery images go through the bundled barcode model.
- **Type a link.**
- **Quick Settings tile:** "Check what I copied" (M11).
- **Edge cases:** text over 10k characters (analyse the start and end); several links; non-English text ("Scout only reads English so far, but here's what the links show"); empty input.
- **Acceptance:** a text verdict in under 300 ms on a mid-range phone, fully offline.

### F2. The verdict screen
- Scout's pose, then the verdict card (shape, word, flavour line).
- The message with red-flag phrases highlighted.
- Red-flag chips grouped by the 4 P's.
- Main button: **What do I do now?** / **How do I check safely?** / **Done**.
- **Call my person.**
- **Read it to me** (TextToSpeech).
- **How Scout knows** (the details).
- **This seems wrong** (feedback stays on the phone).
- One shared `VerdictCard` component for every input type.

### F3. Link checks on the phone (Phony links)
All pure Kotlin in `engine`:
- Link extraction that handles tricks like `hxxp`, `[.]` and spaced-out domains.
- The **Public Suffix List**, to find the real registrable domain.
- **Unicode TR39 confusables** and punycode decoding.
- **Brand look-alike** matching: edit distance plus confusables, against about 300 commonly impersonated brands (Canadian and US first) and their real domains.
- Lists of shorteners and unusual domain endings; raw-IP detection; link-text vs destination mismatch.

### F4. Screenshots and QR codes
- ML Kit Text Recognition v2, with the model bundled. Red-flag phrases are highlighted as boxes drawn over the screenshot.
- **A QR link never opens automatically.** The verdict comes first, then "Open anyway" behind a hold-to-confirm button.

### F5. What do I do now?, plus the emergency flow
- **Likely scam:** don't reply, block (opens the system screen), forward to **7726**, report it (the Canadian Anti-Fraud Centre or reportfraud.ftc.gov, by region), delete.
- **Be careful:** how to verify safely ("Call the number on the back of your card").
- **I already clicked / paid / shared a code:** the user picks what happened and gets a step-by-step checklist that saves its state. Scout's Comfort pose. Opens with "You're not in trouble."

### F6. The scorer: rules plus a measured model
- **Pipeline:** normalise (NFKC, strip zero-width characters, collapse spaced-out words, undo leetspeak) → extract → rules fire red flags (with weights and the text that triggered them) → logistic regression `p` → hard overrides → thresholds → top contributors become the explanation.
- **Training (`training/`, Python):**
  - UCI SMS Spam (CC BY 4.0); the Mendeley SMS phishing set (licence to be confirmed); URLhaus / OpenPhish for bad links; Tranco for good domains.
  - **A hard-negative set I write myself** (real 2FA codes, genuine bank and courier alerts) to keep false alarms down.
  - Features come from the **same Kotlin engine** through `engine-cli`, so training and the app can't drift apart.
  - A **MinHash near-duplicate-aware split**, so near-identical scam templates can't land in both training and test.
  - Exported as `model.json` with a model card.
- **Auto-generated `EVAL.md`:** per-source precision, recall and F1; PR curve; confusion matrix; false-positive examples; an adversarial set.
- **Targets:** Likely-scam precision ≥ 0.97; scam recall (Likely scam + Be careful) ≥ 0.90; ≤ 2% wrongly flagged as Likely scam on the hard negatives.

### F7. `kennel`: server-side link checks
A Ktor service that reuses `engine`.
- **`POST /v1/inspect`**
  - Follows up to 10 redirects without running JavaScript, with a 5 s timeout per hop and a 1 MB size cap.
  - Records each hop (status, TLS issuer, certificate start date).
  - Checks the final page: title, password or card fields, meta or JavaScript redirects.
  - Looks up domain age through RDAP.
  - Optional threat lookups: URLhaus, and Google Safe Browsing or Web Risk.
- **SSRF-safe:** DNS is resolved by the server and private, loopback, link-local, CGNAT and metadata addresses are blocked **on every hop**. Connections are pinned to the IP that was checked (defeats DNS rebinding). Only http/https on ports 80 and 443. Covered by attack tests.
- **Privacy:** no full URLs logged (salted hashes only), results cached 24 h, rate limited per anonymous rotating token, no accounts.
- **"Check without opening the link":** a no-fetch, offline-only option. Fetching from a datacenter means the scammer never sees the user's phone or IP.
- Runs locally in Docker during development (the emulator reaches it at `10.0.2.2`). It deploys to Cloud Run or Fly.io later, on your account.

### F8. Your Pack
- **Phase A, no backend:**
  - Add your person once (contact picker).
  - **Call my person** opens the dialer (no permission needed).
  - **Text my person** opens a prefilled SMS or WhatsApp: *"Scout flagged a likely scam on my phone: gift cards + pretends to be the CRA. Can you call me before I do anything?"*
- **Phase B, end-to-end encrypted alerts:**
  - QR pairing that carries the guardian's X25519 public key.
  - Alerts encrypted with Tink HPKE, containing the verdict and red-flag IDs but **never the message**, relayed through FCM so `kennel` only ever sees ciphertext.
  - Both sides must agree; either can leave; the protected person sees every alert sent about them.
  - **Needs your Firebase project.**

### F9. Daily Walk and the Field Guide
- **Daily Walk** (about 90 seconds):
  - 5 messages: SMS, WhatsApp, email preview, QR poster, marketplace chat.
  - Answer **Scam / Not sure / Real** by swipe *or* by button.
  - Then **Point it out:** tap the red-flag words while Scout points. Earns Biscuits.
  - **Walk streak** shown as paw prints, with one rest day a week.
- **Field Guide:**
  - 52 badges in the 4 P groups, unlocked the first time you spot each one.
  - **"Spotted in the wild"** gold edge when a real check finds that red flag.
  - **Rare sightings** each month.
- **Content:** about 60 scenarios at launch (every red flag at least once, plus real messages so the answer isn't always "scam"), stored as versioned JSON in `content/`.
- **Simple mode:** the Walk is hidden.

### F10. On Watch: automatic scanning (opt-in)
- Uses `NotificationListenerService` on the messaging apps the user picks, with on-device analysis.
- **Likely scam** (and Be careful, if the user opts in) triggers: *"Scout growled at a message in WhatsApp."*
- Nothing is stored unless the user taps the alert. Quiet hours available.
- **Avoids** the SMS permissions and AccessibilityService, which Play restricts.
- **Play requirement:** a prominent disclosure screen plus a matching Data safety entry.
- **Testing note:** sideloaded builds on Android 13+ need "Allow restricted settings" in App info before notification access can be turned on.

### F11. History and privacy
- Local history (verdict, red flags, source). **Message text is not kept unless you turn that on.**
- Delete everything in one tap, with Undo.
- No analytics SDKs, ads or accounts.
- **"What leaves your phone" screen:**
  1. Links, only if the server check is on.
  2. Encrypted Pack alerts.
  3. Rule-pack downloads.

### F12. Signed rule packs
- A weekly WorkManager job fetches `rules.json` and its signature.
- **Ed25519** signature checked against a public key built into the app; the version number must always go up (no rollback).
- Falls back to the built-in rules on any failure.

### F13. Onboarding
1. Meet Scout.
2. **Try it now** with a sample scam: a verdict before any setup.
3. Use Scout from any app (share-sheet demo).
4. Optional: Simple mode, add your person.

**No permission prompts.**

### Stretch (after v1)
- "Ask Scout why" AI explanations: Gemini Nano on the phone, or Claude through `kennel` (opt-in).
- Home-screen widget (walk streak, plus a "Check something" button).
- Family drill (practice scams between pack members, with consent on both sides).
- French and Spanish.
- KMP to reach iOS.

---

## 7. Architecture

```
scout/
├── engine/        Pure Kotlin/JVM: normaliser, extractors, 52 red-flag rules, link checks,
│                  scorer inference, verdict logic. Shared by app + kennel + engine-cli.
├── engine-cli/    JVM CLI: text → features/verdict JSON (training parity).
├── app/           Android: Compose + M3, Hilt, Room, DataStore, WorkManager, ML Kit,
│                  code scanner, TextToSpeech, Tink, FCM (Phase B).
│   └── ui/theme/  Color.kt, Type.kt, Shape.kt, Motion.kt, Haptics.kt (BRAND.md tokens)
│   └── ui/scout/  Scout mascot composable + poses
├── kennel/        Ktor server + Dockerfile + docker-compose.
├── training/      Python pipeline → model.json + EVAL.md.
├── content/       Daily Walk scenarios, Field Guide entries, brand list, rule-pack source (JSON).
├── docs/          Threat model, privacy, design system, screenshots, demo GIF.
└── .github/workflows/
```

**App layers:** `ui` → `domain` → `data` → `engine`.

**Stack:**
- Kotlin 2.x, Navigation Compose, kotlinx.serialization, Ktor client.
- **Tests:** JUnit, Turbine, Robolectric, Compose UI, Roborazzi screenshots.
- **Code quality:** ktlint and detekt.
- **SDK levels:** minSdk 26; target and compile SDK 36.

### Threat model of Scout itself (summary)

| Threat | Mitigation |
|---|---|
| Messages crafted to get past the detector | Normaliser, adversarial test set, rules + model + overrides, signed rule updates |
| `kennel` abused for SSRF or as a proxy | IP checks on every hop, connections pinned to checked IPs, port allowlist, rate limits, size caps |
| `kennel` learns what users check | No URL logging, no accounts, rotating anonymous tokens |
| Pack alerts leak message content | Alerts contain no content, are end-to-end encrypted with HPKE, relay only sees ciphertext |
| A malicious rule pack | Ed25519 signature, pinned key, version can only go up, fallback to built-in rules |
| Someone uses the Pack to monitor a partner | Consent on both phones, the protected person sees every alert, either side can leave, no message content |
| Notification access is a sensitive capability | Per-app allowlist, analysis on the phone, nothing stored by default, clear disclosure |

---

## 8. Build order

**M0–M5 together make a complete offline app you can demo (v0.5).** M6–M8 add depth and fun. M9–M11 come last because they need permissions, accounts or a release process.

| # | Milestone | What's in it | Done when |
|---|---|---|---|
| **M0** | Skeleton and brand system | Multi-module Gradle, version catalog, **all BRAND.md tokens** (colour, type with bundled fonts, shape, motion, haptics), `VerdictCard`, verdict shapes, **Scout composable with Sit / Sniff / Growl / Tilt / Wag poses**, navigation shell, CI, ktlint/detekt, **contrast and readability tests** | `check` and `assembleDebug` green; a design-system preview screen on the emulator shows every pose and verdict in light and dark |
| **M1** | Engine v1 | Normaliser, extractors, all 52 red-flag definitions, text rules, verdict combiner (model stubbed), `engine-cli` | 150+ engine tests, including adversarial normalisation |
| **M2** | Check flow | Home, Paste and check, share target, Sniffing → verdict with highlights, Read it to me, How Scout knows, Room history, onboarding with Try it now | A text shared from another app reaches the verdict in 2 taps on the emulator; screenshots at font scales 1.0/1.5/2.0 |
| **M3** | Link checks on the phone | Public Suffix List, confusables, brand list, shorteners, endings, IP links, link panel | Look-alike tests pass; zero false alarms on the Tranco top 1k |
| **M4** | Screenshots and QR | Photo picker → OCR → highlight overlay; code scanner; gallery QR; QR never opens automatically | A sample screenshot and a QR code each produce a verdict |
| **M5** | What now, emergency flow, Pack Phase A, Simple mode | Plans for each verdict, the "I already…" checklist, 7726 and region reporting, Call / Text my person, **Simple mode** | Every scam or careful verdict leads to an action; Simple mode works start to finish |
| **M6** | Measured model | Python pipeline, MinHash split, `model.json`, `EVAL.md`, app loads the model | Targets met or gaps documented honestly; app and CLI give identical scores |
| **M7** | `kennel` | Ktor service, SSRF guard, redirects, RDAP, page checks, cache, rate limit, Docker, "Check without opening the link" option | SSRF attack tests pass; the emulator gets a redirect chain from local Docker |
| **M8** | Daily Walk and Field Guide | Walk, Point it out, Biscuits, streak, Field Guide, about 60 scenarios, Point / Proud / Nap / Comfort poses | 5 walk messages play end to end; unlocks persist |
| **M9** | On Watch | Notification listener, app allowlist, alerts, disclosure, Alert pose | A posted test notification triggers a growl alert |
| **M10** | Pack Phase B | QR pairing, HPKE, relay, FCM, guardian feed | Two emulators pair and get an encrypted alert *(needs your Firebase)* |
| **M11** | Ship-ready | Signed rule packs, Quick Settings tile, app icon and store assets, accessibility pass, privacy policy, Data safety draft, README with demo GIF, release signing | Release build installs; Accessibility Scanner clean; README done |

---

## 9. How autopilot will work
- **The loop for each milestone:**
  1. Build it.
  2. Write its tests.
  3. Run `./gradlew check assembleDebug`.
  4. Install on `Medium_Phone_API_36.1`, drive it with adb and take screenshots.
  5. Commit.
  6. Post a short progress note with the screenshots.
- **Checked on this PC:** SDK 34–37, build-tools 36.x, the AVDs, JDK 21, Docker, Python 3.12, Node.
- **When I stop and ask:**
  - Anything needing your accounts or keys: Firebase, hosting, Safe Browsing / URLhaus, Play Console.
  - Pushing to GitHub.
  - Play policy grey areas, or scope or brand changes.
  - A test I can't make pass honestly after a few tries (I won't weaken a test to get it green).
- **Mascot art:** I'll build Scout from geometric vectors in Compose so it can animate. Expect clean and charming, not illustrator-polished. If you want, a designer can redraw the parts later without changing the code.

## 10. Success metrics
- **Detection:** the F6 targets, published in `EVAL.md`.
- **Speed:** text under 300 ms, screenshot under 1.5 s, `kennel` under 4 s at p95.
- **Ease of use:** every task in BRAND.md §8 within its tap budget (UI-tested), and a 5-person grandparent test: 30 seconds to a correct answer, unaided.
- **Local-only signals:** walk streaks, how often "What do I do now?" is opened after a scam verdict, and the "This seems wrong" rate.

## 11. Risks

| Risk | Plan |
|---|---|
| Old or US-centric datasets | A self-written modern hard-negative set, labelled as synthetic and kept out of the headline metrics |
| False "Likely scam" verdicts upset users | Thresholds tuned for precision; "Be careful" as the middle ground; feedback button |
| Play rejects On Watch | It's optional; the app works fully without it |
| Mascot looks amateur | Simple geometric style; can be redrawn later without code changes |
| "Scout" name conflict | Trademark check before M11; fallbacks Sniffer and Snout; the name lives only in strings and assets |
| Scope creep | v0.5 = M0–M5, v1 = M0–M9 |

## 12. Decisions still open
1. ~~Name and direction~~ → **Scout** ✅
2. ~~Verdict words~~ → **plain words plus a flavour line** ✅
3. **Region first:** Canada and the US?
4. **First autopilot run:** stop at **v0.5 (M0–M5)** to check in, or go straight through M9?
5. **Backend:** Kotlin Ktor (`kennel`)?
6. **App ID:** `io.github.danielguillaumont.scout`?
7. **Licence:** MIT, Apache-2.0, or private for now?
8. **Flagline:** any code or data to bring in?
