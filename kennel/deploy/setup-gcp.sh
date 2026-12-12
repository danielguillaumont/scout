#!/usr/bin/env bash
# One-time Google Cloud setup so GitHub Actions can deploy kennel to Cloud Run.
# Uses Workload Identity Federation: GitHub proves who it is, so no service-account key exists anywhere.
# Safe to run again. Run it in Google Cloud Shell:
#
#   git clone https://github.com/danielguillaumont/scout && cd scout
#   bash kennel/deploy/setup-gcp.sh scout-26fec danielguillaumont/scout
#
set -euo pipefail
PROJECT="${1:?usage: setup-gcp.sh PROJECT_ID OWNER/REPO}"
REPO="${2:?usage: setup-gcp.sh PROJECT_ID OWNER/REPO}"
REGION="${REGION:-us-central1}" # a Cloud Run free-tier region

gcloud config set project "$PROJECT" >/dev/null
NUM="$(gcloud projects describe "$PROJECT" --format='value(projectNumber)')"

echo "== Turning on the APIs"
gcloud services enable run.googleapis.com artifactregistry.googleapis.com \
  iamcredentials.googleapis.com sts.googleapis.com fcm.googleapis.com

echo "== Image registry (keeps only the 2 newest images, to stay in the free storage)"
gcloud artifacts repositories describe kennel --location="$REGION" >/dev/null 2>&1 ||
  gcloud artifacts repositories create kennel --repository-format=docker --location="$REGION" \
    --description="Scout link server images"
cat > /tmp/kennel-cleanup.json <<'JSON'
[
  {"name": "keep-newest-2", "action": {"type": "Keep"}, "mostRecentVersions": {"keepCount": 2}},
  {"name": "delete-the-rest", "action": {"type": "Delete"}, "condition": {"tagState": "ANY"}}
]
JSON
gcloud artifacts repositories set-cleanup-policies kennel --location="$REGION" \
  --policy=/tmp/kennel-cleanup.json --no-dry-run >/dev/null

echo "== Service accounts"
DEPLOYER="kennel-deployer@$PROJECT.iam.gserviceaccount.com"
RUNTIME="kennel-runtime@$PROJECT.iam.gserviceaccount.com"
gcloud iam service-accounts describe "$DEPLOYER" >/dev/null 2>&1 ||
  gcloud iam service-accounts create kennel-deployer --display-name="Deploys kennel from GitHub Actions"
# The server itself gets an identity with no permissions at all.
gcloud iam service-accounts describe "$RUNTIME" >/dev/null 2>&1 ||
  gcloud iam service-accounts create kennel-runtime --display-name="Runs kennel (no permissions)"
for role in roles/run.admin roles/artifactregistry.writer; do
  gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$DEPLOYER" \
    --role="$role" --condition=None >/dev/null
done
gcloud iam service-accounts add-iam-policy-binding "$RUNTIME" --member="serviceAccount:$DEPLOYER" \
  --role=roles/iam.serviceAccountUser >/dev/null
# The server itself may only send push messages (Pack alerts). No key file: Cloud Run hands it a
# short-lived token. FCM has no narrower role than this one.
gcloud projects add-iam-policy-binding "$PROJECT" --member="serviceAccount:$RUNTIME" \
  --role=roles/firebasecloudmessaging.admin --condition=None >/dev/null

echo "== Let GitHub Actions on $REPO (main branch only) act as the deployer"
gcloud iam workload-identity-pools describe github --location=global >/dev/null 2>&1 ||
  gcloud iam workload-identity-pools create github --location=global --display-name="GitHub Actions"
gcloud iam workload-identity-pools providers describe scout-repo --location=global \
  --workload-identity-pool=github >/dev/null 2>&1 ||
  gcloud iam workload-identity-pools providers create-oidc scout-repo --location=global \
    --workload-identity-pool=github --display-name="Scout repo" \
    --issuer-uri="https://token.actions.githubusercontent.com" \
    --attribute-mapping="google.subject=assertion.sub,attribute.repository=assertion.repository,attribute.ref=assertion.ref" \
    --attribute-condition="assertion.repository=='$REPO' && assertion.ref=='refs/heads/main'"
gcloud iam service-accounts add-iam-policy-binding "$DEPLOYER" --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$NUM/locations/global/workloadIdentityPools/github/attribute.repository/$REPO" >/dev/null

echo
echo "Done. Set these GitHub repository variables (not secrets; nothing here is secret):"
echo "  GCP_PROJECT=$PROJECT"
echo "  GCP_REGION=$REGION"
echo "  GCP_WIF_PROVIDER=projects/$NUM/locations/global/workloadIdentityPools/github/providers/scout-repo"
echo "  GCP_DEPLOY_SA=$DEPLOYER"
echo "  GCP_RUNTIME_SA=$RUNTIME"
