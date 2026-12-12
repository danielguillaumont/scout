# Training (M6)

Turns labelled messages into a trained scorer (`scout-model.json`) and an honest report
(`EVAL.md`). Plain Python 3.10+, no packages to install.

```sh
./gradlew :engine-cli:installDist      # the Kotlin engine, used for features
python training/fetch.py               # lists the public datasets (downloads nothing)
python training/fetch.py --yes         # downloads them into training/data/raw/ (git-ignored)
python training/pipeline.py            # trains and evaluates into training/out/
python training/pipeline.py --report   # also copies EVAL.md to the repo root
python training/pipeline.py --install  # model into the app, only if it passes the ship check
```

The engine needs Java 17 or newer; set `JAVA_HOME` if `java -version` says 1.8.

## What it does

1. **Collect:** the hand-written fixtures (`FixtureTest.kt`) and Daily Walk scenarios, plus any
   dataset from [sources.json](sources.json) that `fetch.py` downloaded.
2. **Split:** repo messages always train (the rules were tuned on them). Public messages are
   grouped with MinHash so near-copies stay on one side, then split 80/20 by group.
3. **Features:** every message runs through `engine-cli --jsonl`, the same engine as the app.
4. **Train:** logistic regression on the 52 red flags plus 5 combinations. Weights stay at zero or
   above, so a red flag can only raise the score and every verdict stays explainable.
5. **Check:** the Kotlin `LearnedScorer` and Python must give the same score for every message, or
   nothing is written.
6. **Report:** `EVAL.md` puts the hand-tuned scorer and the trained model side by side, on held-out
   data and on the (optimistic) development set.

## Shipping a model

`--install` copies the model to `engine/src/main/resources/scout-model.json`, but only if the ship
check passes: on held-out data and on the development set, the trained model must catch at least
as many scams as the hand-tuned weights with no more false alarms, at both "Likely scam" and "Be
careful", and do better somewhere on held-out data. EVAL.md opens with the decision and the
reasons. Until a model passes, the app keeps `heuristic-v1`.

The bias is capped at -3.0, the hand-tuned value, so a message with no red flags still gets "No red
flags found".

Adding a dataset: add an entry to `sources.json` (with its licence) and, if it's a new format, a
reader in `public_rows()`.
