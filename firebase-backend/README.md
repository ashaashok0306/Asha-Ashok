# Apni Sawari Firebase Console Setup (Manual Steps Required by Project Owner)

Provisioning in Google AI Studio has configured:
- **Firebase Project ID:** `gen-lang-client-0923537875`
- **Project Number:** `922287152588`
- **Cloud Firestore Enterprise Database:** `ai-studio-android-apnisawa-6826f5ab-04dd-4931-8b50-0ba1f4437a58`
- **Firebase Authentication:** Google Sign-In (`app/google-services.json`)
- **Android Application Package:** `com.aistudio.apnisawari.pkrtst`
- **Android Client Wiring Ready in Code:**
  - `firebase-messaging` + `ApniSawariMessagingService` + `POST_NOTIFICATIONS` runtime request (Android 13+) + FCM token sync to `/users/{uid}.fcmToken`
  - `firebase-appcheck-playintegrity` (release) & `firebase-appcheck-debug` (debug) wired in `MainActivity.onCreate()` before Firebase calls

The following server & Play Store steps require manual owner approval/activation in Firebase Console and Google Play Console:

1. **Cloud Functions Deployment (Requires Firebase Blaze Plan)**
   - Open Firebase Console → Project `gen-lang-client-0923537875` → Upgrade billing plan to **Blaze (pay-as-you-go)** with explicit owner approval.
   - From `firebase-backend/functions/`, run:
     ```bash
     npm install && npm run build && firebase deploy --only functions --project gen-lang-client-0923537875
     ```
   - Deploys all 10 triggers & callables, including automatic idempotent 10% commission settlement (`commission_ledger`, `wallets`, `owner_administration/commission_summary`) and FCM push notifications.

2. **Firebase Cloud Messaging API (V1)**
   - Verify **Firebase Cloud Messaging API (V1)** is enabled in Firebase Console → Project Settings → Cloud Messaging.

3. **Firebase App Check & Play Integrity**
   - In Firebase Console → **App Check** → register Android app `com.aistudio.apnisawari.pkrtst` with **Play Integrity**.
   - Register your release keystore SHA-256 fingerprint (and debug SHA-256 `75:B1:2F:78:D3:6A:7B:D4:B3:41:A4:90:FD:E9:37:1F:BD:4C:AB:06:07:B2:DE:D3:40:FF:EE:62:4C:B1:2C:23` / Debug secret token for testing) **before** toggling App Check enforcement ON for Firestore & Cloud Functions.

4. **Google Play Release Signing (`.aab`)**
   - Generate or supply your upload keystore (`my-upload-key.jks`, alias `upload`) and set `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` before running `gradle :app:bundleRelease`.
