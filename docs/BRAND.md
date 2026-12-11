# Scout: brand book, ease-of-use rules and style system

> **Status:** v1.0, ready for review. Direction B (the watchdog) with plain verdict words, as you chose.
> This file is the source of truth for anything a user sees or reads. [PLAN.md](PLAN.md) covers what gets built.

---

## 1. Core idea

**Scout is a scruffy rescue dog who sniffs out scams before they bite.**

When something lands on your phone and you're not sure about it (a text, a link, a QR code, a screenshot), you let Scout sniff it first. Scout reacts the way a dog would: a growl, a head tilt or a wag. A plain sentence underneath tells you what it means and what to do next.

**Why a dog works:**
- **Everyone already understands a dog's reactions.** A growl means danger and a wag means fine, with no reading or tech knowledge needed. That makes the mascot part of how the app is used, not just decoration.
- **A sniff test is already how people talk about this.** "Does this pass the sniff test?" means "is this legit?", so the product is a phrase people already use.
- **Dogs are on your side.** A guard dog is loyal to you and only hostile to strangers, which is exactly the relationship we want.
- **It stands out.** The store is full of "Scam-something" apps with shields and padlocks. A dog that grabs your attention doesn't look like any of them.
- **"Rescue dog that rescues you."** A small backstory that gives the brand warmth.

### Taglines
- **Primary:** **"Let Scout sniff it first."** It tells people the one habit we want to build: check before you act.
- **Secondary (store and marketing):** "Scams have a smell. Scout knows it." · "A second nose for every message."

---

## 2. Name

| Item | Value |
|---|---|
| App name | **Scout** |
| Play Store title (30 characters max) | **Scout: Scam Checker** |
| Short description (80 characters max) | **Not sure about a text, link or QR code? Let Scout sniff it first.** |
| Share-sheet label | **Check with Scout** |
| Verb used in copy | "Let Scout sniff it", "Scout it" |
| App ID | `io.github.danielguillaumont.scout` |
| Internal codename for the backend | `kennel` (the server where Scout checks links) |

**What I checked (Dec 2026):** web searches found no scam app named Scout or Tells. Nearby names are taken: Hunch (a scam-training game), Bouncer (a link-checking Chrome extension), Phishy, Snare Scam Detection, Double Check, ScamStöp (which uses "smell test" in its copy), and a dozen or so "Scam ___" apps.

**Still needed before launch:**
- "Scout" is a common word, so many *unrelated* apps use it. That's why the store title carries "Scam Checker."
- Do a proper trademark search (CIPO and USPTO, class 9 software) before publishing.
- **Fallback names** if it's blocked: **Sniffer** (it also means a packet sniffer, a nerdy double meaning) or **Snout**.

**Pronouns:** copy never uses he or she for Scout. Write "Scout" every time ("Scout is growling", "Scout gave it a sniff"). Every user can picture their own dog.

---

## 3. The mascot

### Look
- **Breed:** a scrappy medium-size mutt, mostly terrier, with wiry fur.
- **Signature:** a **dark brown patch over the left eye** and one **floppy ear plus one perky ear**. That lopsided look makes the silhouette recognisable even at icon size.
- **Colours:** Fur Tan body, cream muzzle and chest, Patch Brown patch and ear tips, black nose.
- **Accessory:** a **Collar Blue collar with a round tag**. The tag repeats the app icon shape.
- **Drawn as:** simple geometric vector shapes (circles, rounded rectangles, a few curves). That keeps it sharp at any size and lets Compose animate the ears, tail, eyes, mouth and head separately, with no Lottie or video files.

### Personality
Loyal, alert, a little goofy, never aggressive toward the user. Scout only growls at **scammers**. Think of a good family dog that suddenly goes still and stares at the door.

### Poses
Each is a set of key positions for the vector parts, animated in Compose.

| Pose | When | What it looks like |
|---|---|---|
| **Sit** | Home, idle | Sitting, an occasional ear twitch and blink, tail moving slowly |
| **Sniff** | Analysing | Nose down and moving side to side, little "sniff" puffs |
| **Growl** | Likely scam | Planted stance, ears back, hackles up, a *stern* lip curl (serious, not scary; no bared fangs) |
| **Tilt** | Be careful | Head tilted, one ear up, a question-mark puff |
| **Wag** | No red flags | Relaxed, mouth open, tail wagging |
| **Point** | Daily Walk: "point out the red flag" | A hunting-dog point: one paw lifted, nose aimed |
| **Proud** | Field Guide unlock, streak | Chest out, tag sparkles |
| **Alert** | Watch notification, onboarding | Ears straight up, looking at the camera |
| **Nap** | Empty states, quiet hours | Curled up asleep, a soft "z" |
| **Comfort** | The "I already paid" emergency flow | Sits close, head resting on its paws, gentle eyes. **No playfulness here.** |

**Mascot rules:**
1. Scout's pose always **matches** the verdict word. There are no jokes on scam screens.
2. Scout never covers the verdict text or the main button.
3. With reduce-motion on, Scout holds the pose without animating.
4. TalkBack reads the pose ("Scout is growling.").

---

## 4. Verdicts: the most important part of the app

Big plain words carry the meaning. Scout and colour add feeling. **Every verdict comes through five channels at once:** the word, the colour, a road-sign shape, Scout's pose and a vibration. A "Read it to me" button adds a sixth.

| | **Likely scam** | **Be careful** | **No red flags found** |
|---|---|---|---|
| When | High-confidence scam | Suspicious, or a strong single red flag | Nothing fired |
| Big word | **Likely scam** | **Be careful** | **No red flags found** |
| Flavour line | "Scout is growling. 3 red flags." | "Scout's not sure. Check before you act." | "Scout gave it a sniff. Nothing smelled off." |
| Shape and icon | **Octagon** (like a stop sign) | **Triangle** (like a warning sign) | **Circle** with a check |
| Colour | Scam Red | Careful Amber | Clear Green |
| Scout | Growl | Tilt | Wag |
| Vibration | Two firm pulses | One medium pulse | One light tick |
| Main button | **What do I do now?** | **How do I check safely?** | **Done** |
| Second button | **Call my person** | **Call my person** | "Something still feel off?" |

**Firm rules:**
- **Never say "safe."** The best result is "No red flags found." We report what Scout saw; we don't promise anything.
- The shapes come from road signs everyone knows. This keeps the verdict clear for colour-blind users without relying on colour.
- The verdict screen is **identical** whether the input was a text, a screenshot, a QR code or a link.

---

## 5. How we teach: the 4 P's of scams

The 52 red flags fall into four groups that are easy to remember. This is also the core lesson of the app: **"Every scam has the 4 P's."**

| Group | Meaning | Icon | Examples |
|---|---|---|---|
| **Pressure** | Rushing or scaring you | timer | "Within 24 hours", arrest threats, "Hi Mum, new number", "keep this secret" |
| **Pretending** | Pretending to be someone you trust | id badge | A fake bank, CRA/IRS, a courier, tech support, your boss, a relative |
| **Payment** | Asking for money in a way that's hard to get back | wallet | Gift cards, crypto, wires, release fees, "read me the code" |
| **Phony links** | Links and tech tricks | link | Look-alike domains, shortened links, brand-new sites, "install this app", QR codes that lead to a login page |

- On the verdict screen, red flags appear as **chips** with their group icon in neutral Collar Blue tones. Group colours stay out of the red, amber and green reserved for verdicts.
- Each chip opens a one-paragraph explanation in plain words.

---

## 6. Naming the features

All feature names are plain words with a light dog flavour. Every feature still makes sense if you ignore the dog.

| Feature | Name in the app | Notes |
|---|---|---|
| The check | **Check something** / **Paste and check** | The main action |
| Detail view | **How Scout knows** | URL breakdown, redirect chain, domain age, score |
| Server link check | **Scout checks the link for you** | Option: "Check without opening the link" (offline only) |
| What to do next | **What do I do now?** | A plan for each verdict |
| Emergency flow | **I already clicked / paid / shared a code** | Calm, step-by-step |
| Trusted person or people | **Your Pack** | "Add someone to your pack." The protected person and the guardian are both pack members. |
| Quick contact | **Call my person** / **Text my person** | One tap. Calling uses the dialer, so no permission is needed. |
| Automatic scanning | **On Watch** | "Let Scout keep watch on my messages." |
| The daily game | **Daily Walk** | 5 messages a day, about 90 seconds |
| Points | **Biscuits** | Earned in the Daily Walk |
| Streak | **Walk streak** | Shown as paw prints. One **rest day** a week doesn't break it. |
| Collection | **Scout's Field Guide** | 52 red flags, like a bird-watcher's guide. "Spotted" when you find one. |
| New scam types each month | **Rare sightings** | Delivered through signed rule updates |
| Easier mode | **Simple mode** | See section 9 |

---

## 7. Voice and tone

**Scout doesn't talk; the app talks about Scout.** The copy is a friendly narrator ("Scout sniffed out 3 red flags"), not a cartoon dog voice ("Woof! I fink dis is a scam!"). That keeps it trustworthy for adults, and Scout's poses carry the emotion.

**Personality:** warm, clear, a little playful, never smug.

**Rules:**
1. **Plain words.** Verdicts, buttons and help text must read at grade 6 or below. This is checked automatically: a unit test runs a readability score over every user-facing string resource.
2. **Short.** Headlines are 6 words or fewer. Sentences are 15 words or fewer.
3. **Every serious screen ends with something to do.**
4. **Never shame.** "These are built to fool smart people." The emergency flow opens with: **"You're not in trouble. Here's what to do in the next 10 minutes."**
5. **Puns are allowed only in playful places** (the Daily Walk, the Field Guide, streaks, empty states), and **never** on scam verdicts or the emergency flow.
6. **No fear tactics.** No ALL CAPS, no "!!!", no sirens, no flashing.
7. **Talk to "you."** Contractions are fine.

| ✅ Do | ❌ Don't |
|---|---|
| "They want gift cards. Real companies never ask for that." | "Payment-vector anomaly detected." |
| "This link goes to cra-refund-ca.top, not canada.ca." | "Malicious URL!!!" |
| "Good find. That one fools a lot of people." | "Correct." |
| "Nothing smelled off. If it still feels wrong, call them using a number you trust." | "This message is safe." |
| "Scout's napping. Nothing checked yet." *(empty state)* | "No data." |

**Microcopy samples**
- Home greeting (changes with time of day): "Morning! Anything smell funny?" · "Evening. Got something for Scout?"
- Loading: "Scout's sniffing…"
- Watch notification: **"Scout growled at a message in WhatsApp"** / "From +1 555 0100: asks for gift cards. Tap to see why."
- Daily Walk prompt: "Your walk is ready. 5 messages, about 90 seconds."
- Field Guide unlock: "New sighting: **Gift card request.** You've spotted 19 of 52."
- Pack alert to a guardian: **"Scout growled on Mom's phone"** / "Asks for gift cards, pretends to be the CRA. Maybe give her a call."

---

## 8. Ease of use: the Grandma Rules

The test is simple: **could a 72-year-old who has never seen the app get a correct answer, unaided, within 30 seconds?** Every rule below can be checked.

| # | Rule | How we check it |
|---|---|---|
| 1 | **Two taps to an answer** from wherever the message is | Tap budgets below, covered by UI tests |
| 2 | **Answer first, details on request.** Three layers: verdict → top 3 red flags → How Scout knows | Screen review |
| 3 | **One main button per screen**, full width at the bottom, within thumb reach | Design review |
| 4 | **Five channels for every verdict:** word, colour, shape, Scout's pose, vibration (plus read-aloud) | Screenshot tests in greyscale |
| 5 | **"Read it to me"** on every verdict (Android TextToSpeech) | UI test |
| 6 | **Nothing to set up:** no account, no sign-in, no permission prompts at launch, works offline | First-run test with all permissions denied |
| 7 | **Ask for a permission only when its feature is switched on**, with a Scout illustration and one sentence of why | Review |
| 8 | **Big, forgiving targets:** at least 56dp tall, at least 8dp between targets, no tiny close buttons | Accessibility Scanner, Compose lint |
| 9 | **Readable text:** 18sp body by default, works at 200% system font size with no clipping | Screenshot tests at 1.0, 1.5 and 2.0 font scale |
| 10 | **Calm, not alarming:** red used sparingly, no flashing, no sound by default | Review |
| 11 | **Grade 6 copy** | Readability unit test (section 7) |
| 12 | **Never a dead end:** every error explains itself and offers a next step; "Delete" asks first and offers Undo | Review |
| 13 | **The same screen for every input type** | Shared verdict component |
| 14 | **TalkBack order:** verdict, then reason, then actions; Scout's pose is described | TalkBack walkthrough |
| 15 | **Colour-blind safe:** shapes carry the meaning, AA contrast or better on every text pair | Contrast unit test; simulated deuteranopia screenshots |

### Tap budgets

| Task | Path | Taps |
|---|---|---|
| Check a text from another app | Share → **Check with Scout** → answer | **2** |
| Check something you copied | Open Scout → **Paste and check** (appears when the clipboard has text) | **1** after opening |
| Check a screenshot | Share from Photos → Check with Scout → answer | **2** |
| Scan a QR code | Open Scout → **Scan a QR code** → aim → answer | **1** + aim |
| Call your person after a scam verdict | **Call my person** | **1** |
| Get help after paying a scammer | Verdict → **I already paid** (or the home screen's "I think I've been scammed") | **1** |

### Simple mode
A switch offered in onboarding and settings, which can also be set by a pack member during setup.
- **The whole app is one screen:** Scout at the top, one huge **Check something** button, and one **Call [Name]** button with that person's photo.
- No Daily Walk, no Field Guide, no bottom navigation.
- Text is 1.3× larger and targets are at least 64dp.
- **The verdict screen is the same**, just bigger.

---

## 9. Key screens

1. **Home (normal)**
   - Scout sitting at the top, with the greeting.
   - Input row: a big **Paste and check** card (when the clipboard has text) or **Check something**, plus three tiles: **Screenshot**, **QR code**, **Type a link**.
   - A **Daily Walk** card with paw-print streak, a **Field Guide** progress strip, and **Recent checks**.
   - A persistent **"I think I've been scammed"** text button at the bottom.
   - **Bottom navigation:** Home · Walk · Field Guide · Pack. Settings sits behind the gear icon at the top right.
2. **Sniffing:** Scout sniffing for at least 500 ms so the result doesn't flicker, then the verdict.
3. **Verdict:** Scout's pose → verdict card (shape, word, flavour line) → the message with red-flag phrases highlighted → red-flag chips → main button → Call my person → "How Scout knows."
4. **How Scout knows:** link breakdown (the real domain in bold), redirect steps, domain age, score bar, model and rules version. Monospace font.
5. **What do I do now?:** a short, ordered checklist plus one-tap actions: block, forward to 7726, report to the Canadian Anti-Fraud Centre or the FTC, delete.
6. **I already…:** the user picks what happened (clicked, paid by card, gift card, crypto, e-Transfer, shared a password, shared a code, installed an app) and gets a tailored step-by-step list with progress saved. Scout's Comfort pose.
7. **Daily Walk:** a path with 5 stops. Each message appears as a card; the answer is **Scam / Not sure / Real** by swipe *or* buttons. Then **Point it out**: tap the red-flag words while Scout points. Biscuits and a recap.
8. **Field Guide:** a grid of 52 badges in 4 P groups. Locked entries show a silhouette. Each entry has: what it is, how to spot it, an example and the number of times spotted.
9. **Pack:** members, a "Call" button for each, and the alert feed (for guardians). Pairing happens by QR code.
10. **On Watch setup:** Scout in the Alert pose, a plain explanation, the per-app checklist, then the system permission.
11. **Onboarding** (3 screens, each skippable):
    - **Meet Scout.** Scout trots in.
    - **Try it now.** A pre-loaded sample scam text and one button. The user sees a growl and a verdict before any setup: value before asking for anything.
    - **Use Scout from any app.** A looping animation of Share → Check with Scout.
    - Optional after that: Simple mode, add your person. Never any permission prompts here.

---

## 10. Visual system

### 10.1 Colour

**Light theme (default; warm and paper-like)**

| Token | Name | Hex | Use |
|---|---|---|---|
| `background` | Biscuit Cream | `#FFF7EC` | App background |
| `surface` | Paper | `#FFFFFF` | Cards and sheets |
| `surfaceVariant` | Oat | `#F3E9DA` | Tiles, quiet areas |
| `outline` | Crumb | `#E3D5C0` | 1dp borders |
| `onBackground` | Ink | `#1B2333` | Main text |
| `onSurfaceVariant` | Slate | `#5A6172` | Secondary text |
| `primary` | Collar Blue | `#3049D8` | Main buttons, links, focus |
| `primaryContainer` | Tag Tint | `#E6EAFF` | Red-flag chips, selected states |
| `onPrimaryContainer` | Deep Collar | `#1E2C8C` | Text on Tag Tint |
| `mascot` | Fur Tan | `#D9A066` | Scout only, never text |
| `mascotDark` | Patch Brown | `#6B4423` | Scout details |
| `celebrate` | Tennis Ball | `#C8E64A` | Streaks and unlocks (with Ink text) |

**Verdict colours** are reserved for verdicts and appear nowhere else.

| Verdict | Fill | Tint background | Text on tint |
|---|---|---|---|
| Likely scam | `#E5484D` | `#FCEBEB` | `#A32D2D` |
| Be careful | `#F5A524` | `#FDF1DC` | `#8A5300` |
| No red flags | `#30A46C` | `#E4F5EC` | `#1F6B45` |

**Dark theme (follows the system setting)**

| Token | Hex |
|---|---|
| Background, Night Walk | `#121726` |
| Surface | `#1C2235` |
| Surface variant | `#262D44` |
| Text, Moon Cream | `#F5EEE2` |
| Secondary text | `#AEB4C4` |
| Primary, Collar Blue (light) | `#8C9BFF` |
| Verdict tints | The same hues as fills at about 18% on Surface, with light text: `#FFB3B5`, `#FFD38A`, `#8FE0B5` |

Every text-on-background pair must meet **WCAG AA (4.5:1)**. A unit test computes this for every token pair, in both themes.

### 10.2 Type
All three families are free under the SIL Open Font License, available on Google Fonts and bundled in the app so they work offline.

| Role | Font | Why |
|---|---|---|
| Display, headings, verdict words | **Nunito** (ExtraBold or Bold) | Rounded and friendly, matches Scout, very readable |
| Body and UI | **Atkinson Hyperlegible Next** | Designed by the Braille Institute for low-vision readers; easy to tell apart l/I/1 and O/0, which matters when reading URLs |
| URLs and details | **Atkinson Hyperlegible Mono** | Same family, made for "How Scout knows" |

**Type scale** (sp, size/line height). Body is deliberately larger than Material's default.

| Style | Normal | Simple mode |
|---|---|---|
| Verdict | 32/38 Nunito ExtraBold | 40/46 |
| Headline | 26/32 Nunito Bold | 32/38 |
| Title | 21/28 Nunito Bold | 26/32 |
| Body | **18/27** Atkinson Hyperlegible Next | 22/32 |
| Label / button | 17/22 Atkinson Hyperlegible Next SemiBold | 21/26 |
| Caption (minimum) | 15/20 | 18/24 |
| Mono | 15/22 Atkinson Hyperlegible Mono | 18/26 |

### 10.3 Shape, spacing, elevation
- **Corners:** cards 20dp, buttons 16dp, chips fully rounded, sheets 28dp at the top.
- **Spacing:** 4dp grid; 20dp screen padding; 12dp between items, 24dp between sections.
- **Touch targets:** at least 56dp (64dp in Simple mode). Main buttons are full width and 60dp tall.
- **Elevation:** mostly flat with 1dp Crumb borders. Only the verdict card gets a soft shadow, so it feels like a paper card slid in front of you.

### 10.4 Icons and illustration
- **Material Symbols Rounded**, weight 500, optical size 24, to match the rounded type.
- Group icons: Pressure = `timer`, Pretending = `badge`, Payment = `account_balance_wallet`, Phony links = `link_off`.
- Verdict shapes are custom: octagon, triangle and circle, drawn as vectors.
- **The only illustration is Scout.** Small paw prints and dashed walking paths are allowed as decoration. No stock photos, padlocks, shields or hacker hoodies.

### 10.5 Motion

| Moment | Motion | Duration |
|---|---|---|
| Sniffing | Nose sweep loop | Shown for at least 500 ms |
| Verdict reveal | Scout changes pose → verdict card slides up with a slight overshoot → red flags appear one by one | 250 ms → 320 ms → 60 ms apart |
| Chip tap | Gentle scale to 0.97, then the sheet opens | 120 ms / 280 ms |
| Field Guide unlock | Badge flips and Scout does the Proud pose with a tag sparkle | 450 ms |
| Daily Walk | Card swipes off; Scout trots to the next paw print | 300 ms |
| Reduce motion | Everything becomes a 150 ms crossfade and Scout holds still | — |

**Vibration:** see the verdict table in section 4. Light ticks for Daily Walk answers.
**Sound:** off by default. An optional "Let Scout bark" setting plays one soft woof on a scam verdict.

### 10.6 Logo and app icon
- **App icon (adaptive):** Scout's face, front-on, on a Collar Blue background: tan head, eye patch, one floppy ear, cream muzzle, black nose.
- **Monochrome icon** (for Android 13+ themed icons): the head silhouette with the patch cut out.
- **Wordmark:** "scout" in lowercase Nunito Black, Ink coloured, with the round collar tag hanging from the "t".
- **Small mark** (notifications, favicon): the round collar tag with a paw print.
- **Notification icon:** white paw print (Android needs a single-colour silhouette).

---

## 11. Store presence (draft)

- **Title:** Scout: Scam Checker
- **Short description:** Not sure about a text, link or QR code? Let Scout sniff it first.
- **Screenshot captions** (one per screenshot, Scout in a different pose each time):
  1. "Share any message to Scout" (Sniff)
  2. "Get a clear answer in seconds" (Growl, with the verdict)
  3. "See exactly what's wrong" (red flags highlighted)
  4. "Loop in your person with one tap" (Pack)
  5. "Learn the 4 P's in 90 seconds a day" (Daily Walk)
  6. "Private by design: checks happen on your phone" (Nap)
- **Feature graphic:** Scout in the Growl pose next to a phone showing a fake "CRA FINAL NOTICE" text.

---

## 12. Implementation notes for the build

- Design tokens live in `app/ui/theme/` (`Color.kt`, `Type.kt`, `Shape.kt`, `Motion.kt`, `Haptics.kt`), with no colour values written directly anywhere else. A detekt rule enforces this.
- `Scout` is a composable that takes `ScoutPose` and is built from separate vector parts (`head`, `earL`, `earR`, `eyePatch`, `muzzle`, `tail`, `body`). Each pose is a set of target values; transitions use `updateTransition`.
- `VerdictCard(verdict, flags, onPrimary, onCallPerson)` is the single verdict component shared by every input type.
- **Tests that enforce this book:**
  - Contrast (every token pair, both themes).
  - Readability (grade 6 or below on `strings.xml`).
  - Screenshots at font scales 1.0, 1.5 and 2.0, in light, dark and greyscale.
  - A TalkBack label on every Scout pose.
  - No string containing the word "safe" in any verdict.
