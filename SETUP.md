# Max Task — Setup, Configuration & APK Build Guide

## 1. Pre-Provisioned Firebase Resources
- **Firebase Project ID:** `gen-lang-client-0179571330`
- **Cloud Firestore Named Database ID:** `ai-studio-android-maxtask-adaa1981-407d-43dd-ac28-9966703ed916`
- **Authentication:** Firebase Auth with Google Sign-In (`CredentialManager` + `GetSignInWithGoogleOption`) is pre-configured and verified with your debug signing SHA-1/SHA-256 fingerprints.
- **Security Rules:** Zero-trust rules are defined in `/firestore.rules`, unit-tested in `/firestore.test.js`, and deployed to your named Firestore database.

## 2. Optional Console Configurations (Manual Steps)
The following services are not provisioned automatically inside AI Studio and can be configured in the Firebase / AdMob consoles when preparing for Play Store release:

1. **Google AdMob Production IDs** (currently using Google's official test IDs):
   - Add `ADMOB_APP_ID=ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY` in the **AI Studio Secrets panel** (overrides `.env.example` test ID).
   - In the **Secret Admin Panel → Settings**, update **AdMob Rewarded Ad Unit ID** from the test unit (`ca-app-pub-3940256099942544/5224354917`) to your live rewarded ad unit ID.
2. **Firebase Cloud Functions (AdMob SSV & FCM Push)**:
   - Upgrade your Firebase project to the Blaze plan, then run `firebase deploy --only functions` from the workspace root.
   - Copy the deployed `admobRewardedSsv` HTTPS URL into **AdMob Console → Rewarded Ad Unit → Server-Side Verification (SSV)**.
3. **Additional Auth Providers (Optional)**:
   - If you also want Email/Password + Forgot Password alongside Google Sign-In, enable **Email/Password** in **Firebase Console → Authentication → Sign-in method**.
4. **Firebase Cloud Messaging (FCM)**:
   - In-app real-time notifications are live via Firestore (`/users/{uid}/notifications` and `/announcements`). To enable background OS push notifications, add `firebase-messaging` and deploy `functions/index.js`.

## 3. Secret Admin Panel First-Time Setup
- Open the Home Dashboard and **tap the MAX TASK logo 7 times** to open the hidden Admin Vault.
- Access is restricted by Firestore Security Rules to verified administrator accounts (bootstrapped for your Google account email and any UIDs added to `/admins/{uid}`).
- On first access, initialize your admin vault password (stored strictly as a salted **PBKDF2-HMAC-SHA256** hash in Firestore `/admin_security/config`, never hardcoded in the APK). On first login, the app enforces rotating to a permanent 8+ character password.

## 4. Building an APK / AAB
- Export the project or run:
  - Debug APK: `./gradlew :app:assembleDebug`
  - Release App Bundle: `./gradlew :app:bundleRelease` (using your upload keystore environment variables).
