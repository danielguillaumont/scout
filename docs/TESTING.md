# Testing Scout on your phone

Every change to `main` builds a test version called **Scout Preview** and posts it on the
[preview release page](https://github.com/danielguillaumont/scout/releases/tag/preview). It's the
same app that would go to Google Play, with its own name, so it installs next to the real one.

You need an Android phone running Android 8 or newer. The preview is built for phone chips (ARM)
only, so it won't install on an emulator or an Intel Chromebook: use `./gradlew installDebug` there.

Much of this checklist also runs automatically: `AppFlowsTest` taps through the same screens on an
emulator on every change. A real phone still catches what it can't, such as how things look and feel,
the share menu in other apps, the real tile, the camera and real incoming messages.

## Install it (2 minutes)

1. On your phone, open the [preview release page](https://github.com/danielguillaumont/scout/releases/tag/preview)
   and tap **scout-preview.apk**.
2. Android asks whether your browser may install apps. Allow it, then tap **Install**.
3. Afterwards, turn that permission off again: **Settings → Apps → (your browser) → Install unknown
   apps**.
4. To update later, download and install the newest one the same way. It installs over the old one
   and keeps your data.

Play Protect may warn that it doesn't know the app. That's expected for a test build: tap
**More details → Install anyway**.

## The 10-minute checklist

Tick each one, and note anything that looks wrong, is confusing, or crashes. A screenshot helps a lot.

### 1. First run and checking (3 min)

- [ ] Open **Scout Preview**. The three welcome screens show, and **Maybe later** goes to the home screen.
- [ ] Tap **Check something**, paste this, then tap **Check it**. You should get **Likely scam**, with red
      flags highlighted:
      `CRA: You are eligible to receive a tax refund of $384.20. Claim your deposit here before it expires: https://cra-refund-claim.com`
- [ ] Check this one. You should get **Be careful**:
      `You have won $5,000 cash! To claim, call 1-877-555-0123.`
- [ ] Check this one. You should get **No red flags found**:
      `Mom: dinner at 6 on Sunday, can you bring the salad? Love you`
- [ ] Tap a red flag and read **How Scout knows**. Does it make sense?
- [ ] The checks appear under **Recent checks** on the home screen.

### 2. Getting messages in (3 min)

- [ ] **Share:** in your Messages app (or any app), long-press a message, tap **Share**, pick **Check with
      Scout**. Scout opens with the answer.
- [ ] **Copy and paste:** copy any text, then on the home screen tap **Paste and check**.
- [ ] **Swipe-down tile:** in **Settings**, tap the button to add Scout's tile (Android 13 and newer), or
      add **Check with Scout** by editing your quick settings. Copy a message, swipe down, tap the tile.
- [ ] **Screenshot:** take a screenshot of one of the example messages above (this page works), then tap
      **Screenshot** on the home screen and pick it.
- [ ] **QR code:** tap **QR code** and point it at any QR code. Scout shows where it goes and never opens
      it unless you hold the button.

### 3. On Watch (2 min)

- [ ] **Settings → On Watch.** Follow steps 1 to 3: allow Scout to see new messages, allow warnings, pick
      your messages app.
- [ ] If the switch in step 1 is grey, follow the hint on screen (App info → three dots → Allow
      restricted settings). Android does this for apps installed outside Google Play.
- [ ] Tap **Show me a test warning**. A warning appears; tapping it opens Scout with the answer.
- [ ] Optional: ask someone to text you the CRA example above. Scout should warn you within a few seconds.

### 4. The rest (2 min)

- [ ] **Daily Walk:** do one walk (5 messages). Biscuits and the Field Guide update at the end.
- [ ] **I think I've been scammed:** open it and read the first steps. Clear?
- [ ] **Settings → Your data:** the "What leaves your phone" page says your messages are never sent;
      only links, and Pack alerts if you pair.
- [ ] **Following links:** check the CRA example from step 1 again. Below the answer, Scout shows where
      the link really goes ("Scout followed it for you"). The first check after a quiet spell can take a
      few seconds while the server wakes up.
- [ ] **Settings → Check without opening links:** turn it on, check the CRA example again: you still get
      **Likely scam**, without the "followed it" part. Turn it back off.
- [ ] **Settings → Simple mode:** bigger text and buttons. Turn it back off.
- [ ] **Settings → My person:** add a name and number. After a **Likely scam** answer, Scout offers to
      call or text them.
- [ ] Turn the phone sideways, and try dark mode. Nothing should be cut off.

### 5. Your Pack, with a second phone (5 min)

You need two phones with Scout Preview, side by side. Call them **A** (looks out) and **B** (is looked
out for). Both need internet.

- [ ] On both: Home → **Your Pack**, enter a name.
- [ ] On A: **Show my code**. Allow notifications if asked. A QR code appears.
- [ ] On B: **Scan their code**, scan A's screen. B explains what A will see and asks first. Tap **Yes**.
      B shows A as "Waiting for … to agree".
- [ ] On A: within a few seconds a notification says B wants to join; Your Pack shows **Agree**. Tap it.
- [ ] On B: a notification says you're in A's pack; A now shows as looking out for you.
- [ ] On B: check the CRA example (**Likely scam**). Within a few seconds A gets
      "Scout growled on B's phone" with the red flags and "in Scout", and no message text.
      B's Your Pack lists the alert under **Recent alerts** as sent.
- [ ] On B: check the family example (no red flags). A gets nothing.
- [ ] On either: **Leave**. The other phone gets a notification and the person disappears.
- [ ] Scanning the same code again after pairing, or after 10 minutes, says it ran out.

### 6. New scam rules and today's scam texts (3 min)

- [ ] **Settings:** the version line at the bottom ends in **rules 2**. That means the phone downloaded
      and checked the signed rule pack. If it says no rules, close and reopen Scout with internet on, then
      look again.
- [ ] Check this. You should get **Be careful**, with the red flag **Account check by link**. This one
      comes from the rule pack, so it shows only once the version line says **rules 2**:
      `We detected unusual activity on your account. Verify your identity here: https://acct-check.com/v`
- [ ] Check this. You should get **Likely scam**:
      `Dear customer, your SBI account will be blocked today. Please update your PAN card here: https://sbi-kyc-update.com/x`
- [ ] Check this. You should get **Be careful**:
      `Canada Post: Your parcel cannot be delivered due to an incomplete address. Please confirm your address: https://cp-parcel-info.com/a1`
- [ ] Check this. You should get **Be careful** (not Likely scam), with a line under the answer saying the
      link goes to Bell's real website:
      `Bell: Your account is suspended for non-payment. Pay now at bell.ca/pay to restore service.`
- [ ] Check this. You should get **No red flags found**, because the link is TD's own website:
      `TD: We noticed unusual activity on your account. Review it at https://www.td.com/ca/en/personal-banking`

## Reporting what you find

Open an issue on GitHub, or just send a screenshot and a line about what you expected. Say which
preview number you were on: it's on the release page, and in **Settings → About**.

## For maintainers: how the preview is built

- `.github/workflows/preview.yml` runs on every push to `main`: it builds `:app:assemblePreview`
  (the release build with R8, application ID `io.github.danielguillaumont.scout.preview`), checks the
  signature, and replaces the `preview` pre-release.
- It is signed with a preview-only key from two repo secrets, `SCOUT_PREVIEW_KEYSTORE_BASE64` and
  `SCOUT_PREVIEW_KEYSTORE_PASSWORD` (key alias `preview`). Without them the workflow posts nothing
  and leaves a warning. The preview key only makes each preview install over the last one. It is
  **not** the release key (see [RELEASING.md](RELEASING.md)).
- If the preview key is ever lost or replaced, testers uninstall Scout Preview once and install the
  new one. To make a new key:

  ```sh
  keytool -genkeypair -keystore preview.jks -storetype PKCS12 -alias preview -keyalg RSA \
    -keysize 2048 -validity 10000 -dname "CN=Scout Preview (test builds only)"
  base64 -w0 preview.jks | gh secret set SCOUT_PREVIEW_KEYSTORE_BASE64
  gh secret set SCOUT_PREVIEW_KEYSTORE_PASSWORD     # the password you chose
  ```
