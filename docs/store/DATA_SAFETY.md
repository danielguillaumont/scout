# Google Play Data safety form: draft answers

A draft for the Play Console form, written from what the code does. **Review before submitting**:
the form's wording changes, and two answers below are judgment calls (marked ⚖️).

## Overview

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **Yes**, only when link following is on (and ⚖️ ML Kit, see below). |
| Is all of the user data collected by your app encrypted in transit? | **Yes** (HTTPS only in release builds; cleartext is allowed only for `10.0.2.2` in debug builds). |
| Do you provide a way for users to request that their data is deleted? | **Yes**: history is deleted in the app ("Delete everything"). The server keeps no per-user data. |

## Data types

| Data type | Collected? | Shared? | Notes |
|---|---|---|---|
| Messages (SMS, emails, other in-app messages) | **No** | No | Checked on the device only, including On Watch. |
| Photos and videos | **No** | No | Read on the device by ML Kit. |
| Web browsing → web browsing history | ⚖️ **Yes, if link following is on** | No | Only the URL the user asked Scout to check. Processed to answer the request; cached in memory up to 24 h; logs hold a salted hash only. Purpose: **App functionality**. Optional: **yes** (the user can turn it off). Ephemeral: probably **no**, because of the 24 h cache. |
| App info and performance → diagnostics | ⚖️ **Check ML Kit's disclosure** | No | Google's ML Kit may send API usage and performance metrics. See [ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure) and copy its recommended answers. |
| (Rule pack download) | **No** | No | A weekly download of the same signed file for everyone; nothing about the user is sent. Not a data type. |
| Personal info (name, email, phone, address) | **No** | No | "My person" stays on the device and is never sent. |
| Location, contacts, calendar, files, audio, health, financial info | **No** | No | |
| Device or other IDs | ⚖️ **Yes, if Your Pack is used** | No | Firebase Cloud Messaging registers the device for push (a Firebase installation ID and push token) only after the user pairs. Purpose: **App functionality**. Optional: **yes**. The daily rotating token for links is random, in memory only and not tied to the device. |
| App activity → other actions | ⚖️ **Yes, if Your Pack is used** | No | A Pack alert (verdict, red-flag IDs, app name) is end-to-end encrypted on the device; the server and Firebase only relay ciphertext. Arguably not "collected", since nobody but the paired phone can read it. Purpose: **App functionality**. Optional: **yes**. |

## Security practices

- Data is encrypted in transit: **yes**.
- Users can request deletion: **yes** (in app).
- Committed to Play Families policy: **no** (not designed for children).
- Independent security review: **no** (the SSRF attack tests are public in `kennel/`).

## Sensitive permissions

- **Notification access (`BIND_NOTIFICATION_LISTENER_SERVICE`)**: On Watch is off until the user
  turns it on, after a prominent in-app disclosure (the On Watch screen explains what is read,
  that it stays on the phone and that nothing is saved unless the user taps a warning).
- **Not used**: SMS, call log, AccessibilityService. These are restricted on Play and On Watch was
  designed to avoid them.
