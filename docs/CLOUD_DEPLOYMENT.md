# DRX Universal Compiler v3.0.0 — Google Cloud Deployment Guide

## Architecture
- **Android App (`com.derrex.universalcompiler`)**: Google Sign-In via Credential Manager + Firestore sync on database `ai-studio-android-drxunive-b8424a65-2335-4c95-9a33-2b0626d4147c` + Firebase ID Token auth to Cloud Run.
- **Cloud Run Backend (`backend/`)**: Express + TypeScript API validating Firebase ID tokens, scanning ZIP archives against Zip-Slip, uploading archives to Cloud Storage, and dispatching async Cloud Build jobs.
- **Cloud Build Worker (`build-worker/`)**: Ubuntu 24.04 container with Clang/LLVM, CMake + Ninja, Android SDK + NDK r27, OpenJDK 17, Gradle 8.11, `pawncc` 3.10.10, and `arduino-cli`.

## 1. Enable Required Google Cloud APIs
```bash
gcloud config set project derrexblog-471614
gcloud services enable \
  run.googleapis.com \
  cloudbuild.googleapis.com \
  storage.googleapis.com \
  artifactregistry.googleapis.com \
  firestore.googleapis.com
```

## 2. Create Cloud Storage Bucket & Artifact Registry Repo
```bash
gcloud storage buckets create gs://drx-universal-compiler-artifacts-derrexblog-471614 \
  --location=us-central1 --uniform-bucket-level-access

gcloud artifacts repositories create drx-workers \
  --repository-format=docker \
  --location=us-central1
```

## 3. Build & Push the Custom Build Worker Container
```bash
gcloud builds submit ./build-worker \
  --tag us-central1-docker.pkg.dev/derrexblog-471614/drx-workers/drx-build-worker:3.0.0
```

## 4. Provision Service Account & Least-Privilege IAM Roles
```bash
gcloud iam service-accounts create drx-cloudrun-sa \
  --display-name="DRX Cloud Run Compiler Service"

SA="drx-cloudrun-sa@derrexblog-471614.iam.gserviceaccount.com"

gcloud projects add-iam-policy-binding derrexblog-471614 \
  --member="serviceAccount:$SA" --role="roles/cloudbuild.builds.editor"
gcloud projects add-iam-policy-binding derrexblog-471614 \
  --member="serviceAccount:$SA" --role="roles/storage.objectAdmin"
gcloud projects add-iam-policy-binding derrexblog-471614 \
  --member="serviceAccount:$SA" --role="roles/datastore.user"
```

## 5. Deploy Cloud Run Backend
```bash
gcloud run deploy drx-compiler-backend \
  --source ./backend \
  --region us-central1 \
  --service-account "$SA" \
  --allow-unauthenticated \
  --set-env-vars="GCP_PROJECT_ID=derrexblog-471614,GCP_REGION=us-central1,GCS_BUCKET_NAME=drx-universal-compiler-artifacts-derrexblog-471614,FIRESTORE_DATABASE_ID=ai-studio-android-drxunive-b8424a65-2335-4c95-9a33-2b0626d4147c,WORKER_IMAGE_URI=us-central1-docker.pkg.dev/derrexblog-471614/drx-workers/drx-build-worker:3.0.0"
```
(Note: `--allow-unauthenticated` only permits public TLS reachability at Cloud Run ingress; every `/api/*` mutation/build route strictly enforces Firebase ID token verification in `requireFirebaseAuth`.)

## 6. Connect Android App
1. Copy the Cloud Run service URL (e.g. `https://drx-compiler-backend-xxxxx.a.run.app`).
2. Open **Backend Diagnostics** in DRX Universal Compiler, paste the URL, and tap **Save & Probe**.
