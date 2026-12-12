# Hosting kennel (the link server)

`kennel` runs on **Google Cloud Run** in the Scout Firebase project (`scout-26fec`), region
`us-central1`, at `https://kennel-je57fp7eea-uc.a.run.app`. GitHub Actions deploys it ([deploy-kennel.yml](../.github/workflows/deploy-kennel.yml))
whenever the server code changes on `main`, and you can run it by hand from the Actions tab.

## Keeping the bill near zero

| Limit | Why |
|---|---|
| At most **1** instance | Heavy traffic gets "busy" answers instead of more servers and a bigger bill. |
| **0** instances when idle | Nothing runs, and nothing is billed, when nobody is checking links. |
| CPU only during requests | Billed only while a link is actually being followed. |
| 512 MB memory, 30 s timeout | The smallest size that runs the server comfortably. |
| 16 requests at a time, 30 a minute per phone | kennel's own limits, inside that one instance. |
| Only the 2 newest images kept | Stays inside Artifact Registry's free storage. |
| Budget alert at CA$5 | Emails the account owner at 50%, 90% and 100%. A budget **warns**; it doesn't stop charges. The limits above are what keep the cost down. |

At Scout's size this should stay inside Cloud Run's monthly free allowance. Check
**Firebase console → Usage and billing** to see the actual cost.

Cold starts: with no instance running, the first link check after a quiet spell takes a few
seconds longer while the server starts. The app shows the on-phone answer first, so nobody waits on it.

## Security

- No keys: GitHub Actions signs in with **Workload Identity Federation**, which accepts only this
  repository's `main` branch. There is no service-account key to leak.
- The deployer account can deploy Cloud Run and push images, nothing else.
- The server runs as `kennel-runtime`, whose only permission is sending push messages (Firebase
  Cloud Messaging) for Pack alerts. It gets a short-lived token from Cloud Run, never a key file.
- Pack alerts (`POST /v1/relay`) are sealed on the phone; the server passes on ciphertext it can't
  read, logs only "sent" or "failed", and limits each phone to 6 alerts a minute so nobody can be
  flooded.
- The server keeps no URLs: logs have a salted hash, and the salt is random each time it starts.
- Rule packs (`GET /v1/rules`) are signed during the deploy with the `RULES_SIGNING_KEY` secret
  (Ed25519). The server only hands the file out; a server that was taken over couldn't sign a new
  one, and apps refuse anything unsigned or older. See [rules/README.md](../rules/README.md).

## One-time setup (already done for scout-26fec)

1. Put the Firebase project on the Blaze plan, with a budget.
2. In Google Cloud Shell:

   ```sh
   git clone https://github.com/danielguillaumont/scout && cd scout
   bash kennel/deploy/setup-gcp.sh scout-26fec danielguillaumont/scout
   ```

3. Set the five repository variables it prints (`gh variable set NAME --body VALUE`).
4. Run **Deploy kennel** from the Actions tab.

## Turning it off

```sh
gcloud run services delete kennel --region us-central1
```

The app keeps working without it: links are then checked on the phone only.
