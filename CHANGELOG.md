# Changelog

All notable changes to Scout. Versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Phone numbers and two-letter names
- UK-style numbers with a leading 0 (07700 900123, 0800 123 4567, 09050000327) count as phone
  numbers, so "to claim, call ..." and "call this number" checks see them.
- A two-letter company name like "TD" counts when the link is on that company's own site: a real
  TD notice linking to td.com no longer gets "Be careful".
- No new false alarms; two more 2011 prize scams get "Be careful". New `ExtractorsTest`.

### Daily Walk: today's scam texts
- 10 new practice messages (70 in all), based on what the recent smishing data shows is common: a
  blocked debit card, an "incomplete address" parcel, an account check that doesn't say which
  account, a power cut threat, reward points "in cash" and a "restricted" bank account.
- 4 of them are real look-alikes, so the lesson is the difference: a missed delivery with nothing
  to tap, a locked card that says to call the number on the card, a sign-in notice that links to
  the company's own site, and a parcel waiting at the post office.

### Real company links cap the verdict at "Be careful"
- When every link goes to the real website of the company the text names, and there's no number to
  call, nothing to reply to and no risky way to pay, Scout says "Be careful", not "Likely scam", and
  explains why on the verdict screen. A genuine "Bell: account suspended, pay at bell.ca" text was
  "Likely scam" before.
- A real website plus a phone number is still "Likely scam": the number is the trap.
- No change on any test set; `engine-cli --jsonl` reports `capped`.

### A threat plus a link
- "Your account will be suspended. Verify here: <link>" now gets "Be careful" even when the text
  doesn't say who it's from. A link to the named company's real website doesn't count.
- Held-out recent scams with any warning: 38.5% to 39.4%, with no new false alarms.
- EVAL.md now counts the missed recent scams whose link was cut off in the report.

### Rule pack version 2: account checks by link
- **RS02, Account check by link:** "verify your account", "restore access", "unusual activity", "if
  this wasn't you" with a link to tap. It's a rare sighting in the rule pack, so the Field Guide keeps
  its 52 red flags.
- A sighting that needs a link ignores a link to the real website of the company the message names,
  so a genuine Netflix or Apple notice that links to its own site isn't flagged. That counts the
  company's own subdomains too (appleid.apple.com).
- `engine-cli --rules rules.json`; the pipeline and EVAL.md now score with the published pack.
- On the held-out recent scams: "Likely scam" 20.4% to 20.9%, any warning 36.9% to 38.5%, with no new
  false alarms. 12 new tests, including 5 real notices that use the same words.

### Catches more of today's scam texts
- New test set: 14,000 English smishing texts that people reported publicly, mostly 2019-2023
  (Agarwal et al., IMC 2025, CC BY 4.0). It stays on the developer's machine; EVAL.md has the numbers.
- On its held-out part, "Likely scam" went from 4.7% to 20.4% and any warning from 20.2% to 36.9%,
  with no new false alarms on the 4,500 real messages of the 2011 set.
- Rules now know "your account will be blocked", "update your KYC / PAN card", "cannot be delivered
  due to an incomplete address", "returned to the warehouse", "redeem your points in cash", and the
  ATO, Auspost, Jio, Airtel, SBI, HDFC and other big names abroad whose fakes reach Canadian phones.
- "Your card has been locked" only counts as a threat when the text also has a link: real banks
  send that with a number to call.
- A link to the real website of the company the text names no longer adds suspicion: a genuine
  CRA, PayPal, FedEx or Amazon notice that links to its own site now gets "No red flags".
- 18 new fixtures (9 scams, 9 real notices that use the same words), also run with the rule pack.

### Accessibility
- The emulator tests run Google's Accessibility Test Framework (latest checks, warnings fail too)
  on the whole screen at every tap: tap target size, screen-reader labels, text contrast. A canary
  test with a tiny unlabelled button proves the checks really run. Scout passed with no findings.

### New scam rules without an app update
- Signed rule packs (PLAN.md F12): new scam types ("rare sightings", `RS` IDs) and brands live in
  `rules/rules.json`. kennel serves the pack, signed with Ed25519 at deploy time, at `/v1/rules`.
  The app checks for it at most once a week, uses it only if the signature matches the key built
  into the app and the version is higher than any it has seen, and otherwise keeps its rules.
- Sightings match plain phrases, never regular expressions, so a pack can't slow Scout down.
- The first pack adds **RS01, Offer to get back lost money** (fund recovery scams).
- CI runs every fixture and the top 1,000 sites with the pack installed.
- `engine-cli rules-check`, `rules-sign` and `rules-keygen`.

### Your Pack (family alerts)
- Pair two phones in person with a QR code; both people agree. When Scout sees a likely scam on a
  phone, the people looking out for its owner get a heads-up with the red flags and the app, never
  the message. Alerts are end-to-end encrypted (HPKE through Tink) and relayed by kennel and
  Firebase Cloud Messaging, which only see ciphertext. Either side can leave; the protected person
  sees every alert sent about them. Push registration happens only once Your Pack is used.
- New `pack` module with the protocol and 15 tests (forgery, replay, tampering, reused codes).
- kennel: `POST /v1/relay`, sending as the server's own Google account (no key file), rate limited
  per sender and per recipient.

### Link following
- The link server (kennel) is hosted on Google Cloud Run with tight cost limits, and release and
  preview builds use it. Scout can now show where a link really goes, how old the site is and
  whether the page asks for a password. Turn it off in **Settings → What leaves your phone**.
  See [docs/HOSTING.md](docs/HOSTING.md).

### Store
- Play-sized store screenshots (1080×1920) and the 1024×500 feature graphic, made on an emulator by
  the new **Store screenshots** workflow, in `docs/store/screenshots/`.

### Testing
- **Scout Preview:** every change to main builds the release version as a separate "Scout Preview"
  app and posts it on the `preview` pre-release, ready to install on a phone. Each new preview installs
  over the last. A 10-minute phone checklist is in [docs/TESTING.md](docs/TESTING.md).
- **Device tests:** 16 tests tap through the real app on an emulator on every change.
- The preview leaves out the x86 copies of ML Kit's native code, roughly halving the download.

### Detection
- Catches "You've won! To claim, call ..." prize texts, including "2nd attempt to contact you".
  Real "you won the raffle" and scholarship messages stay clean.
- First held-out numbers, on the public UCI SMS Spam Collection: no false alarms on 911 real
  messages, and Be careful or higher on 14% of its spam (up from 9%), most of which is marketing
  rather than scams. See [EVAL.md](EVAL.md).

### Training
- The trained model can no longer flag a message with no red flags (bias capped).
- `pipeline.py` has a ship check: `--install` refuses a model that is worse anywhere than the
  hand-tuned scorer. `--report` copies EVAL.md to the repo root. Today's model fails the check, so
  the app keeps the hand-tuned scorer.

## [0.9.0] - 2026-12-11

First public pre-release.

### Check anything
- Share a text, email or link to Scout, paste it, type it, pick a screenshot or scan a QR code.
- Three plain answers: **Likely scam**, **Be careful** or **No red flags found**, with Scout the
  dog's reaction, the red flags highlighted in the message and a "How Scout knows" panel.
- 52 red flags in four groups (pressure, pretending, payment, phony links), built and tested on
  hand-written fixtures for Canada and the US.
- Link check on the phone: look-alike names, disguised letters, brand names in the wrong place,
  unusual web endings, shorteners.
- Optional link following through Scout's own server (`kennel`), which opens the link so you
  don't have to, with SSRF protection. Off in release builds until it's hosted.

### What to do next
- Step-by-step help for Canada and the US: who to call, how to report, how to lock a card.
- "My person": one tap to call or text someone you trust.
- Simple mode with big buttons and fewer choices. Read it to me.

### Practise
- The Daily Walk: five practice messages a day, Biscuits, streaks and Scout's Field Guide.

### On Watch (opt-in)
- Checks new messages from the apps you pick as they arrive, on the phone, and warns you without
  showing the message. Uses notification access, not SMS or Accessibility.

### Privacy
- "What leaves your phone" screen and a public [privacy policy](PRIVACY.md). No ads, no tracking,
  no accounts.
- Quick Settings tile: copy a message, swipe down, tap **Check with Scout**.

### Detection
- 8 more scam types caught in the December coverage batch: tolls, job tasks, crypto doubling,
  call-back refunds, Interac look-alikes, fake tech support, government threats and advance fees.

[Unreleased]: https://github.com/danielguillaumont/scout/compare/v0.9.0...HEAD
[0.9.0]: https://github.com/danielguillaumont/scout/releases/tag/v0.9.0
