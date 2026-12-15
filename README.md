<p align="center">
  <img src="app/src/main/res/drawable-nodpi/ic_launcher_foreground.png" width="88" alt="Notes">
</p>

<h1 align="center">Notes</h1>

<p align="center">
  <b>100% offline Android notes with Markdown preview and an encrypted hidden vault.</b><br>
  Zero <code>INTERNET</code> permission — your notes never leave your device.
</p>

<p align="center">
  <img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-3B82F6">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3B82F6">
  <img alt="100% Offline" src="https://img.shields.io/badge/Network-100%25%20offline-22C55E">
  <img alt="AES-256-GCM" src="https://img.shields.io/badge/Vault-AES--256--GCM-8B92A5">
</p>

---

## Features

* **100% offline & private** — no network permission, no cloud sync, no trackers. Everything lives in local SQLite.
* **Fast writing & Markdown preview** — clean editor with instant Markdown rendering, search, note pinning, and delete/restore.
* **Encrypted hidden vault** — protected with **Android Keystore (`AES/GCM/NoPadding`, 256-bit)**, revealed only through a configurable search trigger and unlocked via **Android Biometric** authentication.
* **Backup & portability** — built-in file Import / Export so you always control your data.

## Download

Grab the latest signed APK from [Releases](https://github.com/meow-dot-py/notes-android/releases/latest).

## Tech Stack

* **Language / UI:** Kotlin, Jetpack Compose (`compose-bom:2025.05.00`, Material 3)
* **Storage:** Local SQLite (`SQLiteOpenHelper`)
* **Security:** `AndroidKeyStore` (`AES-256-GCM`) + `androidx.biometric`
* **Targets:** Android 8.0+ (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`)

## Building

Requires **JDK 17** and **Android SDK Platform 36**.

```bash
./gradlew :app:assembleDebug       # Debug APK
./gradlew :app:assembleRelease     # Release APK (uses keystore.properties if present)
```

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

## License

MIT — Copyright (c) 2026 Johann 'M' Nestorida. See [LICENSE](LICENSE).
