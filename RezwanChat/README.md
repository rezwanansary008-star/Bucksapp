# Rezwan Chat (Android — Kotlin & Jetpack Compose)

**Rezwan Chat** is an original native Android messaging application built with Kotlin, Jetpack Compose, Material 3, and Firebase (Authentication, Cloud Firestore, Cloud Storage, and Cloud Messaging). Every screen displays a subtle, non-overlapping `"by Rezwan"` watermark in the bottom-right corner.

---

## Implemented Features

1. **Google Sign-In & Profile Bootstrap**
   - Uses Android **Credential Manager** (`GetGoogleIdOption`) + Firebase Auth (`GoogleAuthProvider`).
   - Creates/updates public directory profile (`user_profiles/{uid}`), private PII/FCM token (`users_private/{uid}`), and SHA-256 email lookup (`email_lookup/{sha256}`) on sign-in, with sign-out support.
2. **Friends & Privacy-Preserving Discovery**
   - Search users by display name, `@handle`, or exact email (hashed client-side via SHA-256 before querying `email_lookup` so raw email addresses stay private).
   - Send, accept, and decline friend requests; mutual friend edges written atomically; view friend profiles and start 1:1 conversations.
3. **Role-Managed Groups**
   - Create groups with name, optional Firebase Storage cover picture, and initial friends.
   - Supports `ADMIN` and `MEMBER` roles. Admins can rename the group, change its picture, add/remove members, and promote/demote roles. Regular members can view group profile/members, send messages, and leave the group.
4. **24-Hour Statuses (Text & Photo)**
   - Post colored text statuses or photo statuses (uploaded to Firebase Storage) visible to friends for 24 hours (`expiresAt = createdAt + 24h`).
   - Displays author details, relative posted time, and live expiry countdown.
5. **Status Responses & Private Delivery**
   - Status viewer includes quick emoji reaction buttons (`❤️ 😂 🔥 👍 😮`) and a private reply composer.
   - Delivers responses both as a `STATUS_REPLY` message inside the 1:1 chat with the status owner and as an in-app notification record (`notifications/{id}`).
6. **Profiles & Media**
   - View/edit display name, bio, and profile picture (DP) via Android Photo Picker + Firebase Storage, with graceful fallback initials avatars when DPs are missing.
7. **Notifications (FCM + In-App)**
   - Registers FCM token in `users_private/{uid}`, handles Android 13+ `POST_NOTIFICATIONS` permission, renders incoming push messages via `RezwanFirebaseMessagingService`, and shows an unread badge + Notifications screen.

---

## What Requires Firebase Console & Local Setup

Because no secrets, API keys, or `google-services.json` are included in source control, complete these steps before running or releasing:

1. **Create a Firebase Project**
   - Open [Firebase Console](https://console.firebase.google.com/) and create a project (or use an existing one).
2. **Register the Android App**
   - Package name: `com.rezwan.chat`
   - Add your **SHA-1** and **SHA-256** signing certificate fingerprints (required for Google Sign-In!).
   - Run `./gradlew signingReport` in Android Studio to print your debug/release SHA-1 and SHA-256.
   - Download `google-services.json` and place it at `RezwanChat/app/google-services.json`.
3. **Enable Firebase Products**
   - **Authentication -> Sign-in method**: Enable **Google** (this also populates the `client_type: 3` OAuth Web Client ID in `google-services.json` used by `default_web_client_id`). Re-download `google-services.json` after enabling Google Sign-In!
   - **Cloud Firestore**: Create database, then deploy `firestore.rules` and `firestore.indexes.json`:
     ```bash
     firebase deploy --only firestore:rules,firestore:indexes
     ```
   - **Firebase Storage**: Enable Storage, then deploy `storage.rules`:
     ```bash
     firebase deploy --only storage
     ```
   - **Cloud Messaging (FCM)**: Enabled by default. Note: client-side Firestore `notifications` documents are created automatically; to trigger background device push notifications automatically on new messages/replies, deploy a Cloud Function listening to `notifications/{id}` `onCreate` and sending via Firebase Admin Messaging to `users_private/{recipientId}.fcmToken`.

---

## Building a Signed Installable APK

> **Note:** No APK was compiled in the cloud generation environment because Android SDK, JDK, and Gradle are not present there. Run the commands below locally in Android Studio or your terminal.

### Option A: Android Studio (GUI)
1. Open the `RezwanChat` folder in **Android Studio** (Ladybug / 2024.2+ recommended).
2. Place your `google-services.json` in `RezwanChat/app/google-services.json`.
3. Let Gradle sync (`File -> Sync Project with Gradle Files`).
4. Go to **Build -> Generate Signed App Bundle / APK... -> APK -> Next**.
5. Create or select your `.jks` keystore, choose `release`, and finish.
6. The signed APK is generated at `app/release/app-release.apk`.

### Option B: Gradle CLI
1. Create a release keystore (if you don't have one):
   ```bash
   keytool -genkey -v -keystore release-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias rezwan-chat
   ```
2. Copy `keystore.properties.example` to `keystore.properties` in `RezwanChat/` and fill in your keystore path and passwords.
3. Build the signed release APK and run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleRelease
   ```
4. Output APK path:
   `app/build/outputs/apk/release/app-release.apk`
5. Install onto a connected device via ADB:
   ```bash
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
