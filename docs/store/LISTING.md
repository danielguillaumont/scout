# Google Play listing (draft)

Copy-ready text for the Play Console. Limits are Play's; the counts are checked by hand.
The voice follows [BRAND.md](../BRAND.md): plain words, grade 6, never "100% safe".

## App details

| Field | Text | Limit |
|---|---|---|
| App name | Scout: Scam Checker | 30 (19 used) |
| Short description | Not sure about a text, link or QR code? Let Scout sniff it first. | 80 (65 used) |
| Category | Tools | |
| Tags | Security, Productivity | |
| Contact | GitHub issues link; a contact email is required by Play: use a dedicated address, not a personal one | |
| Privacy policy | https://github.com/danielguillaumont/scout/blob/main/PRIVACY.md | |
| Content rating | Everyone (no user content shared, no ads, no purchases) | |
| Ads | No | |
| Target audience | 18+ (not designed for children) | |

## Full description

> 4,000 characters max. Plain text; Play allows a few emoji.

```
Got a strange text, email or link? Let Scout sniff it first. 🐾

Scout is a friendly scam checker. Share a message, paste it, or pick a screenshot, and Scout tells you in seconds:

🔴 Likely scam
🟡 Be careful
🟢 No red flags found

Then it shows you exactly why, right in the message, and what to do next.

WHAT SCOUT CATCHES
• Fake bank, tax office (CRA, IRS), courier and phone company messages
• "Hi Mum, new number" texts asking for money
• Gift card, crypto and wire transfer requests
• Unpaid toll and fake fine texts
• Fake job offers and "task" jobs
• Look-alike websites (rbc-secure-help.com is not RBC)
• Fake tech support, refund call-backs, romance and investment scams
• QR codes that lead somewhere sketchy

WHAT TO DO NEXT
Scout doesn't just say "scam". It gives you clear steps for Canada and the US: who to call, where to report, and how to lock your card if you already paid.

CALL YOUR PERSON
Save someone you trust. One tap calls or texts them when something feels off.

SIMPLE MODE
Big buttons, fewer choices and a voice that reads the answer out loud. Made with grandparents in mind.

ON WATCH (OPTIONAL)
Pick the apps you want Scout to watch, like Messages or WhatsApp. Scout checks new messages as they arrive and warns you if one looks like a scam. The warning never shows the message itself. You turn it on, and you can turn it off any time.

THE DAILY WALK
Five practice messages a day. Spot the scams, earn Biscuits, keep your streak and fill in Scout's Field Guide of 52 red flags.

PRIVATE BY DESIGN
• Your messages are checked on your phone. They are never sent anywhere.
• No ads. No tracking. No accounts.
• See exactly what leaves your phone in Settings.
• Open source: every rule Scout uses is public on GitHub.

Scout can't promise a message is safe. No app can. But it can help you stop, look and check before you tap, pay or reply.
```

## Screenshots and feature graphic

Ready to upload, in [`store/screenshots/`](screenshots/): 1080×1920 phone screenshots and the
1024×500 feature graphic. Play rejects screenshots whose long side is more than twice the short
side, so the 1080×2400 design shots in `docs/screenshots/` can't be used. To make a fresh set after a
UI change, run **Store screenshots** from the Actions tab and download its artifact.

| File | Caption (BRAND.md §11) |
|---|---|
| `1-home.png` | Share any message to Scout |
| `2-verdict.png` | Get a clear answer in seconds |
| `3-the-link.png` | See exactly what's wrong |
| `4-call-your-person.png` | Loop in your person with one tap |
| `5-daily-walk.png` | Learn the 4 P's in 90 seconds a day |
| `6-private-by-design.png` | Private by design |
| `feature-graphic.png` | Feature graphic: Scout growling at a fake CRA text |

## Sensitive permission declaration (notification access)

Play reviews apps that use `NotificationListenerService`. Suggested answer:

> Scout is a scam checker. Its optional On Watch feature uses notification access so it can check
> new messages from apps the user picks (for example SMS and WhatsApp) for scam signs, on the
> device, and warn the user. It is off by default; the user turns it on after an in-app disclosure
> that explains what is read. Message text is never sent off the device or stored unless the user
> opens a warning. Scout does not use SMS or Accessibility permissions.

Record a short video of the On Watch setup for the review (Play often asks for one).
