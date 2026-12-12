# Scout privacy policy

_Last updated: 11 December 2026_

Scout is a scam checker. It is built so that **your messages never leave your phone**.
This page says exactly what Scout keeps, what it sends, and why.

## The short version

- Scout checks messages, screenshots and QR codes **on your phone**.
- If a message has a link, Scout can send **just the link** to its server so the server can open it
  for you. You can turn this off.
- No ads, no tracking, no analytics, no accounts.

## What stays on your phone

| What | Where it goes |
|---|---|
| The messages you check (shared, pasted, typed) | Checked on your phone. Never sent anywhere. |
| Messages On Watch checks (if you turn it on) | Checked on your phone as they arrive. Nothing is saved unless you tap Scout's warning. |
| Screenshots and photos | Read on your phone with Google's ML Kit. Never uploaded. |
| QR codes | Read on your phone. The link inside is never opened for you. |
| History | Kept on your phone: the answer, the red flags, the website of any link, and when. The message itself is kept only if you turn on "Keep message text". History is excluded from backups. "Delete everything" removes it. |
| Your person (name and phone number) | Kept on your phone, only to call or text them when you tap the button. |
| Daily Walk progress | Kept on your phone. |

## What can leave your phone

### Links, if link following is on

When a message you check has a link, Scout may send **that link and nothing else** to Scout's
server ("kennel"). The server opens the link from the internet, without running any code from the
page, and tells the app where the link really goes, how old the website is and whether the page
asks for a password or card number.

- The message the link came from is **never** sent.
- The app sends a random token that changes every day so the server can stop abuse. It is not
  linked to you, your phone or your account (there are no accounts).
- The server's logs never contain links: only a scrambled fingerprint of each link, used to count
  repeats.
- Results are kept in the server's memory for up to 24 hours so a popular scam link isn't opened
  again and again, then forgotten. Nothing is written to disk.
- To look up a website's age, the server asks the public RDAP service (rdap.org and the registry
  for that website's ending) about **the website's name only**.
- Turn this off any time: **Settings → What leaves your phone → Check without opening links**.

The server runs on Google Cloud Run in the United States (Iowa), in Scout's own Google Cloud
project. Google hosts it and doesn't get anything from Scout beyond what any hosting provider sees.
The source code is public in the [`kennel/`](kennel) folder.

### Your Pack (family alerts), only if you pair with someone

Your Pack lets people look out for each other. Pairing happens in person: one phone shows a QR
code, the other scans it, and **both people agree** on their own phones.

- When Scout sees a **likely scam** on a phone, the people looking out for its owner get a
  heads-up with the **red flags** (like "asks for gift cards") and the **app** it was in.
  **Never the message**, who sent it or anything else on the phone. The alert format has no place
  for a message.
- Each alert is **end-to-end encrypted** (HPKE: X25519 and ChaCha20-Poly1305, through Google's
  Tink library) on the sending phone, so only the receiving phone can read it.
- It travels through Scout's server and Google's Firebase Cloud Messaging. They see an encrypted
  box and the receiving phone's push token, nothing more. The server keeps nothing and logs only
  whether sending worked.
- To receive alerts, a phone registers with Firebase Cloud Messaging (Google). Scout does this
  only once you use Your Pack, and unregisters when you leave your last pack. Google's
  [Firebase privacy information](https://firebase.google.com/support/privacy) applies to that.
- The person being looked out for sees every alert sent about them in Your Pack. Either person
  can leave at any time; the other phone is told.
- Pack names, keys and alerts are stored on the phone, encrypted with a key kept in the Android
  Keystore, and are not backed up.

### New scam rules

About once a week, Scout downloads a file of new scam rules from its server. It is the same file for
everyone, and the request contains nothing about you, your phone or your messages. Like any web
request, it comes from your phone's internet address. Scout checks the file's signature and uses it
only if it really comes from the Scout project.

### Google's ML Kit

Scout reads screenshots and QR codes with Google's ML Kit, which runs on your phone. Google says ML
Kit may send Google basic information about how the reader itself runs (for example, which version
is used and how fast it was), and may download model updates. It does not send your pictures or
the text in them. See Google's
[ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure).

The camera QR scanner is provided by Google Play services.

### Things you start yourself

If you tap **Call** or **Text** for your person, or a reporting link such as the Canadian
Anti-Fraud Centre or the FTC, Scout hands that over to your phone's dialer, messaging app or
browser. Scout never sends anything on its own.

## Permissions

| Permission | Why |
|---|---|
| Internet | Only to send a link to Scout's server, if link following is on. |
| Notifications (Android 13+) | To warn you when On Watch finds a likely scam. |
| Notification access (you turn it on in system settings) | Only for On Watch, and only for the apps you pick. |
| Vibrate | Gentle haptics. |

Scout does **not** ask for SMS, contacts, location, microphone, storage, or accessibility access.
Screenshots come through the system photo picker, which shares only the picture you choose.

## Children

Scout isn't made for children under 13 and doesn't knowingly collect anything from anyone.

## Changes

If this policy changes, the new version will be posted here with a new date. The full history of
this file is public on GitHub.

## Contact

Questions? Open an issue at <https://github.com/danielguillaumont/scout/issues>.
For security problems, see [SECURITY.md](SECURITY.md).
