# Scout 🐾

**Let Scout sniff it first.** An Android app that tells you, in plain words, whether a text, email, link, screenshot or QR code is a scam, and what to do about it.

[![CI](https://github.com/danielguillaumont/scout/actions/workflows/ci.yml/badge.svg)](https://github.com/danielguillaumont/scout/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android 8+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

<table>
  <tr>
    <td><img src="docs/screenshots/verdict-scam.png" width="200" alt="A delivery text judged Likely scam, with Scout growling and the red flags listed"></td>
    <td><img src="docs/screenshots/link-panel.png" width="200" alt="The link panel showing a look-alike Wealthsimple website and the words Don't open this link"></td>
    <td><img src="docs/screenshots/simple-verdict.png" width="200" alt="A grandparent scam with the scammy words highlighted and buttons to call or text a trusted person"></td>
    <td><img src="docs/screenshots/walk-point.png" width="200" alt="The Daily Walk game: the player tapped the words don't tell mom and found a red flag"></td>
  </tr>
  <tr>
    <td align="center"><sub>Plain verdict</sub></td>
    <td align="center"><sub>Where the link really goes</sub></td>
    <td align="center"><sub>Call or text my person</sub></td>
    <td align="center"><sub>Daily Walk game</sub></td>
  </tr>
</table>

## Why

Scams don't win because people are careless. They win because they're built to rush you: *your account is locked*, *pay the fee today*, *don't tell mom*. The people hit hardest, often older parents and grandparents, are the least likely to know what a look-alike domain is.

Scout is for them. No account, no jargon, no setup. Share the message, and a scruffy rescue dog gives one of three answers:

| | Verdict | Scout |
|---|---|---|
| 🛑 | **Likely scam** | growls |
| ⚠️ | **Be careful** | tilts its head |
| ✅ | **No red flags found** | wags |

Scout never says "safe". It says what it found, shows the exact words that gave the scam away, and tells you what to do next.

## Features

- **Check anything:** share a text or email from any app, paste it, pick a screenshot (read on the phone with ML Kit), or scan a QR code. QR links are never opened automatically.
- **See why:** the red-flag words are highlighted in the message and boxed on the screenshot. Every flag explains itself in one plain sentence.
- **Where the link really goes:** look-alike sites (`rbc-secure-help.com`, `paypa1.com`), brands in the wrong place (`paypal.com.account-verify.ru`), disguised letters from other alphabets, short links and odd endings.
- **Link following, without opening it:** optionally, Scout's server (`kennel`) follows the link for you and reports the redirects, the real destination, the site's age and whether the page asks for a password or card number. Only the link is sent, never the message, and one switch turns it off.
- **What do I do now?:** step-by-step plans for Canada and the US covering who to call, how to report (Canadian Anti-Fraud Centre, FTC, IC3, forward to 7726) and how to lock your card. Plus an "I think I've been scammed" emergency flow.
- **My person:** one tap to call or text someone you trust after a scary verdict.
- **Simple mode:** two big buttons and nothing else, for anyone who wants it plain.
- **Daily Walk:** a 90-second daily game. Five messages: scam, real or not sure? Then point out the red flags. Earn Biscuits, keep a paw-print streak and fill in Scout's Field Guide of 52 red flags.
- **On Watch (opt-in):** Scout checks new messages from the apps you pick (Messages, WhatsApp, Gmail and others) as they arrive, on the phone, and growls if one looks like a scam. The warning says who it's from and why, never the message. It uses Android's notification access, not the SMS or Accessibility permissions.
- **Quick check from anywhere:** copy a message, swipe down, tap **Check with Scout** in Quick Settings.
- **Read it to me:** every verdict can be read aloud.

## How it works

Messages are checked **on the phone**. The `engine` module is pure Kotlin (no Android, no network), shared by the app, the command-line tool and the server.

```mermaid
flowchart LR
    A[Text, screenshot<br/>or QR code] --> B[Normalise<br/>undo filter-dodging tricks]
    B --> C[Extract<br/>links, phones, money]
    C --> D[52 red-flag rules<br/>the 4 P's of scams]
    C --> E[Link checks<br/>Public Suffix List, brands,<br/>look-alikes, homoglyphs]
    E -. optional .-> K[kennel server<br/>redirects, site age,<br/>login pages]
    D --> S[Score and<br/>hard overrides]
    E --> S
    K -.-> S
    S --> V[Verdict, highlights<br/>and what to do now]
```

1. **Normalise:** undo the tricks scammers use to slip past filters: zero-width characters, `g1ft c@rds`, `G I F T  C A R D S`, Cyrillic look-alike letters, fullwidth text.
2. **Extract:** links (including defanged ones like `hxxp://evil[.]top`), phone numbers and money amounts.
3. **Red flags:** 52 flags in the **4 P's of scams**: Pressure, Pretending, Payment and Phony links. Each records the exact words that triggered it.
4. **Link checks:** the real registrable domain from the full Public Suffix List, a brand list with each brand's real domains, look-alike and homoglyph detection, shorteners, raw IP links and unusual endings.
5. **Follow the link (optional):** `kennel` follows redirects and meta refreshes without running JavaScript, looks up the domain's age over RDAP and reads at most 1 MB of the final page.
6. **Verdict:** weighted flags plus combination bonuses, and hard overrides for patterns that are always scams (gift cards plus someone official, a "safe account", asking for your one-time code).

## Proof, not promises

| Check | Result |
|---|---|
| Engine tests (rules, normaliser, links, scoring, rule packs, 150+ real-world fixtures, also run with the published rule pack) | 350 passing |
| False alarms on the [Tranco](https://tranco-list.eu/) top 1,000 websites | **0** |
| Daily Walk messages where the game and the checker disagree | 0 of 60 (2 need the server and are named in the test) |
| `kennel` attack tests: cloud metadata, private ranges, IPv6 tricks, DNS rebinding, `file://`, redirect loops, huge and slow pages | 29 passing |
| App tests, including a grade-6 reading level for every string Scout says | 35 passing |
| `kennel` Docker image: builds, runs read-only, refuses the cloud metadata address, keeps URLs out of its logs | Checked on every change |
| Minified (R8) release build | Built on every change |
| Device tests: an emulator taps through first run, checking, share, paste, the tile path, settings, privacy, On Watch, Daily Walk, help and Your Pack, with accessibility checks (tap targets, labels, contrast) on every tap | 22 passing, on every change |
| False alarms on 911 held-out real texts (UCI SMS Spam Collection) | 0 ([EVAL.md](EVAL.md)) |
| Trained model vs. hand-tuned weights | Not shipped: it fails the ship check ([EVAL.md](EVAL.md)) |

Run them all with `./gradlew check` (and `./gradlew connectedDebugAndroidTest` with an emulator or phone attached).

## Privacy

- Messages never leave the phone, including the ones On Watch checks. By default, history keeps only the verdict, the red flags and the link's website, not the message, unless you choose to keep it.
- With link following on, only the link goes to `kennel`. It has no accounts, uses an anonymous token that changes daily, logs only salted hashes of URLs and keeps results in memory for 24 hours.
- Release builds have no server address yet, so today they run fully offline.
- No ads, no analytics, no trackers.
- In the app, **Settings → What leaves your phone** shows all of this with your current settings. The full [privacy policy](PRIVACY.md) is also what the Play listing links to.

## Project layout

| Module | What it is |
|---|---|
| [`engine/`](engine) | Pure Kotlin scam engine and its tests |
| [`engine-cli/`](engine-cli) | Command-line front end; `--jsonl` mode for batch scoring |
| [`app/`](app) | Android app (Jetpack Compose, Material 3, Room, DataStore, ML Kit) |
| [`kennel/`](kennel) | Ktor server that follows links safely ([how it stays safe](kennel/README.md)) |
| [`content/walk/`](content/walk) | The 60 Daily Walk messages, as versioned JSON |
| [`training/`](training) | M6 pipeline: public data, MinHash split, trained scorer, `EVAL.md` (plain Python) |
| [`docs/`](docs) | [Build plan](docs/PLAN.md), [brand book](docs/BRAND.md), [phone testing](docs/TESTING.md), [releasing](docs/RELEASING.md), [store listing](docs/store/LISTING.md), screenshots |

## Build and run

**Just want to try it?** Install the latest test build, **Scout Preview**, from the
[preview release](https://github.com/danielguillaumont/scout/releases/tag/preview) and follow the
[10-minute phone checklist](docs/TESTING.md).

To build it yourself, you need JDK 17+ and the Android SDK.

```bash
./gradlew check                 # style, all tests, lint
./gradlew :app:installDebug     # install on a running emulator or phone
./gradlew :engine-cli:run --args="'CRA FINAL NOTICE: pay the balance with gift cards today'"
./gradlew :kennel:run           # link server on :8080 (the emulator reaches it at 10.0.2.2)
```

## Roadmap

- [x] **M0** App shell, brand system and Scout's poses
- [x] **M1–M2** Scam engine and the check flow (share sheet to verdict)
- [x] **M3** Link checks with zero false alarms on the top 1,000 sites
- [x] **M4** Screenshots and QR codes
- [x] **M5** What to do now, emergency flow, my person, Simple mode
- [x] **M7** `kennel`, the link-following server
- [x] **M8** Daily Walk and Field Guide
- [ ] **M6** A small trained model, with measured precision and recall in `EVAL.md` *(pipeline, loader and held-out numbers done; the trained model doesn't beat the hand-tuned one yet, so it isn't shipped)*
- [ ] **M9** On Watch: opt-in checking of incoming notifications *(built; waiting for an on-device test)*
- [ ] **M10** Family alerts: end-to-end encrypted, never including the message *(built: QR pairing, HPKE, relay through kennel and FCM, the Pack screen; waiting for a two-phone test)*
- [ ] **M11** Play Store release *(done: privacy policy, Data safety draft, Quick Settings tile, release signing and workflow, store text, Play-sized screenshots and feature graphic. Left: signing key, Play Console setup, real-phone tests)*

## Contributing

Issues and pull requests are welcome, especially new scam examples (with personal details removed), red flags Scout misses, and translations. Please read [SECURITY.md](SECURITY.md) before reporting anything security-related.

## Credits and licence

MIT, see [LICENSE](LICENSE). Bundled: the [Public Suffix List](https://publicsuffix.org/) (MPL-2.0), and the [Nunito](https://fonts.google.com/specimen/Nunito) and [Atkinson Hyperlegible](https://www.brailleinstitute.org/freefont/) fonts (SIL OFL, see [docs/licenses](docs/licenses)).

> Scout can miss things, and it can't promise a message is safe. When in doubt, ask someone you trust.
