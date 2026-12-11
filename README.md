# RelayPulse

**Cross-platform DM & Group Chat Automation for TikTok, Instagram, and Snapchat.**

---

## Overview

RelayPulse is a native Android application built with Kotlin and Jetpack Compose for managing Direct Messages and Group conversations across **TikTok**, **Instagram**, and **Snapchat** from a single workspace. You can sign in directly to your personal social accounts, import active DM and group threads, and schedule recurring custom messages every **8 hours**.

---

## Features

- **Direct Account Sessions** — Built-in web portal with persistent cookie sessions to sign in to your personal TikTok, Instagram, and Snapchat accounts, sync conversations, and dispatch messages.
- **8-Hour Automated Scheduling** — Mark any individual contact or group chat to send recurring templated messages (`{name}`, `{platform}`, `{time}`) every 8 hours (or 4h / 12h / 24h) in the background using `WorkManager`.
- **Notification Bridge & Quick Reply** — Captures incoming DM notifications via `NotificationListenerService` and supports instant inline replies when available.
- **Custom Webhooks & Official APIs** — Supports custom JSON webhook relays and official Instagram / TikTok Business messaging endpoints.
- **Cloud Sync & Isolation** — Google Sign-In via Jetpack Credential Manager with per-user isolated Cloud Firestore storage for connected platforms, chat targets, and delivery logs.
- **3-Mode Animated Theming** — Switch smoothly between **System**, **Light**, **Dark**, and **Cyber Neon AMOLED** modes with DataStore persistence and spring-driven UI transitions.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose + Material Design 3
- **Background Jobs:** AndroidX WorkManager
- **Persistence:** Cloud Firestore + Jetpack DataStore Preferences
- **Authentication:** Firebase Auth + Google Credential Manager
- **Networking:** OkHttp

---

## Download & Build APK

### Download APK and Source
1. Open https://github.com/itzsawadirow1/RelayPulse-Dm-Automation/releases/latest
2. Download **`RelayPulse.apk`** to install the app.
3. Download **`RelayPulse-Source.zip`** for the project source.

### Local Build
```bash
if [ -f debug.keystore.base64 ] && [ ! -f debug.keystore ]; then
  base64 -d debug.keystore.base64 > debug.keystore
elif [ ! -f debug.keystore ]; then
  keytool -genkeypair -v -keystore debug.keystore -storepass android \
    -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi
chmod +x gradlew
./gradlew :app:assembleDebug
```
The compiled APK will be output to:
`app/build/outputs/apk/debug/app-debug.apk`

To create a source archive from the committed project without including local build output or signing keys:
```bash
git archive --format=zip --prefix=RelayPulse/ HEAD -o RelayPulse-Source.zip
```

Google Sign-In and cloud sync require valid Firebase project configuration; the included APK build does not replace those credentials.

### Configure Firebase
The Firebase Android configuration is stored at `app/google-services.json`. The Android application ID is `com.aistudio.relaypulse.vqnmzk` to match this Firebase project. Enable Google as a Firebase Authentication provider and create a Cloud Firestore database. If you replace the Firebase project, use its matching `google-services.json` and update the application ID to the package registered in Firebase. Without Firebase configuration, the app opens a setup screen instead of crashing; sign-in, cloud sync, and messaging tools remain unavailable.

GitHub Actions signs release APKs with a persistent upload key stored as the repository secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, and `RELEASE_KEY_PASSWORD`. Create an upload keystore locally with `keytool -genkeypair -v -keystore relaypulse-upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000`; keep the passwords private. Add the keystore's Base64 content and both passwords as the three repository Actions secrets. Find its certificate fingerprint with `keytool -list -v -keystore relaypulse-upload.jks -alias upload`, register the SHA-1 in Firebase project settings, then download the refreshed `google-services.json` so Google Sign-In recognizes the release APK. Never commit or share the keystore.

