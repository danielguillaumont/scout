# Releasing Scout

## One-time setup: the signing key

Android only installs apps signed with a key, and every update must be signed with **the same key**.
Lose it and you can never update the app. Create it once, on your own machine:

```sh
keytool -genkeypair -v -keystore scout-release.jks -alias scout -keyalg RSA -keysize 4096 -validity 10000
```

- Keep `scout-release.jks` and both passwords in a password manager, plus one offline backup.
- `*.jks` and `keystore.properties` are git-ignored. Never commit them.
- For Google Play, turn on **Play App Signing**: Google keeps the app key, and this one becomes
  your upload key, which Google can reset if it's lost.

### Signing on your machine

Create `keystore.properties` in the repo root:

```properties
storeFile=C:/path/to/scout-release.jks
storePassword=...
keyAlias=scout
keyPassword=...
```

Then `./gradlew :app:assembleRelease` (APK) or `./gradlew :app:bundleRelease` (App Bundle for Play).
Environment variables `SCOUT_KEYSTORE`, `SCOUT_KEYSTORE_PASSWORD`, `SCOUT_KEY_ALIAS` and
`SCOUT_KEY_PASSWORD` work too and take priority.

### Signing on GitHub

Add four repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `SCOUT_KEYSTORE_BASE64` | The keystore, base64-encoded: `base64 -w0 scout-release.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("scout-release.jks"))`) |
| `SCOUT_KEYSTORE_PASSWORD` | Keystore password |
| `SCOUT_KEY_ALIAS` | `scout` |
| `SCOUT_KEY_PASSWORD` | Key password |

## Each release

1. Update `versionCode` (always up by one) and `versionName` in `app/build.gradle.kts`.
2. Move the **Unreleased** notes in `CHANGELOG.md` under a new `## [x.y.z]` heading.
3. Merge to `main`, then tag: `git tag v0.9.0 && git push origin v0.9.0`.
4. The **Release** workflow runs every test, builds a signed APK and App Bundle, and attaches them to
   a GitHub pre-release with SHA-256 checksums.
5. For Play: upload the `.aab` in the Play Console. Store text and the Data safety answers are in
   [docs/store](store/).

Without a server URL, release builds have link following off and work fully offline. To turn it on,
host `kennel` (see [kennel/README.md](../kennel/README.md)) and set `KENNEL_URL` for `release`.

## Before the first Play release

- [ ] Signing key created and backed up; Play App Signing on.
- [ ] Privacy policy URL: `https://github.com/danielguillaumont/scout/blob/main/PRIVACY.md`.
- [ ] Data safety form from [docs/store/DATA_SAFETY.md](store/DATA_SAFETY.md).
- [ ] Store listing from [docs/store/LISTING.md](store/LISTING.md); screenshots and feature graphic
      from [docs/store/screenshots](store/screenshots/) (Play-sized, made by the **Store screenshots** workflow).
- [ ] On Watch tested on a real phone, including the Play notification-access declaration.
- [ ] Trademark search for "Scout" in the app category (fallback names: Sniffer, Snout).
- [ ] Accessibility Scanner pass on a real device. The emulator tests already run Google's
      Accessibility Test Framework on every screen they tap through (tap targets, labels,
      contrast; warnings fail too), so this mostly covers what they don't reach: large font
      sizes, TalkBack reading order and On Watch notifications.
