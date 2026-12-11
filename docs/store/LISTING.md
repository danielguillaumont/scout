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

## Screenshots (phone, 1080×1920 or larger)

Captions from BRAND.md §11. The four in `docs/screenshots/` cover 2, 3, 5 and part of 1; the rest
need a device session.

1. "Share any message to Scout": home screen (Sniff)
2. "Get a clear answer in seconds": `verdict-scam.png` (Growl)
3. "See exactly what's wrong": `link-panel.png`
4. "Loop in your person with one tap": verdict with the Call button (Pack)
5. "Learn the 4 P's in 90 seconds a day": `walk-point.png`
6. "Private by design": What leaves your phone (Nap)

Feature graphic (1024×500): Scout in the Growl pose next to a phone showing a fake
"CRA FINAL NOTICE" text.

## Sensitive permission declaration (notification access)

Play reviews apps that use `NotificationListenerService`. Suggested answer:

> Scout is a scam checker. Its optional On Watch feature uses notification access so it can check
> new messages from apps the user picks (for example SMS and WhatsApp) for scam signs, on the
> device, and warn the user. It is off by default; the user turns it on after an in-app disclosure
> that explains what is read. Message text is never sent off the device or stored unless the user
> opens a warning. Scout does not use SMS or Accessibility permissions.

Record a short video of the On Watch setup for the review (Play often asks for one).
