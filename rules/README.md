# Rule packs

`rules.json` is the rule pack: new scam types ("rare sightings") and brands that reach the app
without an app update (PLAN.md F12).

- **Sightings** match plain phrases on normalised text, as whole words. No regular expressions, so a
  pack can't slow the engine down. `needs` can ask for a link, a phone number, either one
  (`CONTACT`) or an amount of money as well. `LINK` means a link to somewhere other than the real
  website of a company the message names: "Netflix: ... netflix.com/account" doesn't count.
- **Measure before publishing:** `python training/pipeline.py --report` scores every dataset with
  this file installed, and CI runs every fixture with it. A new sighting should catch more without
  a single new false alarm.

| ID | Sighting | Version |
|---|---|---|
| RS01 | Offer to get back lost money (fund recovery) | 1 |
| RS02 | Account check by link ("verify your account", "unusual activity", "if this wasn't you") | 2 |
- **Brands** add a name, the words that identify it in a web address and the domains it really owns.
  A link that uses the words but isn't on those domains is flagged as a look-alike. List every real
  domain, or real links will be flagged too.
- **Raise `version`** every time. The app never accepts a version lower than or equal to the one it has.

## Publishing

Merging a change here to `main` redeploys `kennel`. The deploy signs `rules.json` with the
`RULES_SIGNING_KEY` secret (Ed25519) and serves it at `/v1/rules`. Apps built with the matching
`RULES_PUBLIC_KEY` repository variable check for a new pack at most once a week, check the
signature and the version, and fall back to the built-in rules if anything is wrong.

Before merging, the engine tests run every fixture and the top-1,000 sites with this pack installed,
so a phrase that flags real messages fails CI.

```sh
./gradlew :engine-cli:run --args="rules-check ../rules/rules.json"
```

## Keys

`./gradlew :engine-cli:run --args="rules-keygen"` prints a new key pair. The private key goes in the
`RULES_SIGNING_KEY` secret only; the public key goes in the `RULES_PUBLIC_KEY` variable. If the
private key is ever lost or leaked, make a new pair: apps pick up the new public key with their next
update, and refuse packs signed with the old key from then on.
