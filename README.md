# RelayPulse

**Cross-platform DM & Group Chat Automation for TikTok, Instagram, and Snapchat.**

Built by **Zenkai**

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

### Direct Download (GitHub Releases)
1. Open the **Releases** section on the right side of this repository (or open the **Actions** tab -> **Build RelayPulse Android APK**).
2. Download **`RelayPulse.apk`** and install it on your Android device.

### Local Build
```bash
if [ -f debug.keystore.base64 ] && [ ! -f debug.keystore ]; then
  base64 -d debug.keystore.base64 > debug.keystore
fi
chmod +x gradlew
./gradlew :app:assembleDebug
```
The compiled APK will be output to:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Author

Developed and maintained by **Zenkai**.
