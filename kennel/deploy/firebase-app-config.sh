#!/usr/bin/env bash
# Prints the Firebase settings the Android app needs (package, app ID, API key) for each registered
# app, so they can be stored as GitHub repository variables. Run in Google Cloud Shell:
#   bash kennel/deploy/firebase-app-config.sh scout-26fec
# Firebase API keys identify the project; they aren't secrets (access is controlled by Firebase
# rules and the server). We still keep them out of the repo and restrict them to Android apps.
set -euo pipefail
PROJECT="${1:?project id}"
T="$(gcloud auth print-access-token)"
API="https://firebase.googleapis.com/v1beta1/projects/$PROJECT/androidApps"
for app in $(curl -fsS -H "Authorization: Bearer $T" "$API" | python3 -c 'import json,sys; [print(a["appId"]) for a in json.load(sys.stdin)["apps"]]'); do
  curl -fsS -H "Authorization: Bearer $T" "$API/$app/config" | python3 -c '
import json, sys, base64
c = json.loads(base64.b64decode(json.load(sys.stdin)["configFileContents"]))
for x in c["client"]:
    print("APP", x["client_info"]["android_client_info"]["package_name"], x["client_info"]["mobilesdk_app_id"], x["api_key"][0]["current_key"])
'
done | sort -u
echo "SENDER $(gcloud projects describe "$PROJECT" --format='value(projectNumber)')"
