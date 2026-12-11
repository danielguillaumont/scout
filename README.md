# Scout

> **Let Scout sniff it first.** A scruffy rescue dog who sniffs out scams before they bite.

Scout is an Android app for non-technical people. Share any text, screenshot, link or QR code with Scout and get a plain answer:

| | Verdict | Scout |
|---|---|---|
| 🛑 | **Likely scam** | growls |
| ⚠️ | **Be careful** | tilts its head |
| ✅ | **No red flags found** | wags |

…plus the red flags it found, highlighted in the message, and exactly what to do next.

**Status:** under active development. See [docs/PLAN.md](docs/PLAN.md) for the build plan and [docs/BRAND.md](docs/BRAND.md) for the brand book.

## How it works

Everything runs **on your phone**. The `engine` module is pure Kotlin (no Android, no network) and is shared by the app, the `engine-cli` tool and, later, the `kennel` link-checking server.

1. **Normalise**: undo the tricks scammers use to dodge filters (zero-width characters, `g1ft c@rds`, `G I F T  C A R D S`, Cyrillic look-alike letters, fullwidth text).
2. **Extract**: links (including defanged `hxxp://evil[.]top`), phone numbers, money amounts.
3. **Red flags**: 52 red flags in the **4 P's of scams** (Pressure, Pretending, Payment, Phony links), each with the exact words that triggered it.
4. **Link checks**: the full Public Suffix List to find the real registrable domain, look-alike brand detection (`rbc-secure-help.com`, `paypa1.com`, `arnazon-support.com`), punycode and homoglyph detection, brands in the wrong place (`paypal.com.account-verify.ru`), shorteners, raw IP links, unusual endings.
5. **Score and verdict**: weighted red flags plus combination bonuses, and hard overrides for combinations that are always scams (gift cards + someone official, "safe account", asking for your code).

## Modules

| Module | What it is |
|---|---|
| `engine/` | Pure Kotlin scam engine and its tests |
| `engine-cli/` | Command-line front end (`--jsonl` mode feeds the training pipeline) |
| `app/` | Android app (Jetpack Compose) |

## Build

Requires JDK 17+ and the Android SDK.

```bash
./gradlew check            # style, unit tests, lint
./gradlew :app:assembleDebug
./gradlew :engine-cli:run --args="'CRA FINAL NOTICE: pay with gift cards'"
```

## License

MIT. The Public Suffix List is © Mozilla contributors, MPL-2.0.
