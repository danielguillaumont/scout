# kennel

The small server that follows a link **for** the user, so their phone never opens it (PLAN F7).
It reuses the `engine` module, so the server and the app always agree on what a red flag is.

## API

`POST /v1/inspect` with `{"url": "https://bit.ly/..."}` and an optional `X-Scout-Token` header
(the app sends a random token that lives in memory and changes daily). The answer is a
`ServerReport` from `engine`:

```json
{
  "url": "http://github.com",
  "finalUrl": "https://github.com/",
  "hops": [
    {"url": "http://github.com/", "status": 301, "via": "http"},
    {"url": "https://github.com/", "status": 200, "tlsIssuer": "Sectigo Limited", "certAgeDays": 42}
  ],
  "domainAgeDays": 7003,
  "page": {"title": "GitHub"}
}
```

A link that can't be followed comes back with `blocked` (refused for safety) or `error`
(timeout, site doesn't exist, bad certificate), in plain words the app can show as-is.
`GET /health` answers `ok`.

The app turns the report into red flags with `ScoutEngine.analyze(text, reports)`:
hidden short links (PL02), brand-new sites (PL03), redirect mazes (PL08) and password or card
pages on new or copycat sites (PL09), plus any look-alike flags the final destination raises.

## Safety (SSRF)

A server that fetches any URL it's given is a classic way into a private network. kennel:

- allows only `http`/`https` on ports 80 and 443, and no `user:password@` in links;
- resolves every hostname itself and refuses the hop if **any** address is not public
  (private, loopback, link-local and cloud metadata `169.254.169.254`, CGNAT, multicast,
  documentation ranges, IPv4-mapped and NAT64 IPv6, unique-local, 6to4, Teredo);
- checks IP literals directly, since they never reach DNS;
- connects only to the addresses it checked, so DNS rebinding can't swap in a private one;
- re-checks **every** redirect and meta refresh, stops after 10 hops, never runs JavaScript;
- gives each hop 5 seconds and reads at most 1 MB of the final page;
- ignores proxy settings from the environment.

`SsrfTest` runs these attacks against a real local server (metadata, private ranges, loopback
on other ports, `[::1]`, `[::ffff:7f00:1]`, `0.0.0.0`, decimal `2130706433`, `localhost`,
`file://`, `gopher://`, user info, odd ports, redirect loops, huge pages, slow pages).

## Privacy

- No accounts. Rate limits are per anonymous token (or client address if none): 30 a minute.
- Logs never contain URLs: only a salted hash, the hop count and the outcome.
  Set `KENNEL_LOG_SALT` in production.
- Results are cached in memory for 24 hours; domain ages for 7 days. Nothing is written to disk.

## Run it

```bash
./gradlew :kennel:run                                   # http://localhost:8080
docker compose -f kennel/docker-compose.yml up --build  # same, in Docker
```

The debug app talks to `http://10.0.2.2:8080`, which is this computer as the Android emulator
sees it. Release builds have no server URL yet, so link following is off until kennel is
hosted (Cloud Run or Fly.io, on your account).

## Not done yet

- Threat feeds (URLhaus, Google Safe Browsing or Web Risk) need API keys.
- Behind a load balancer the client address is the balancer's; trust `X-Forwarded-For` only
  once it's deployed behind a known proxy.
