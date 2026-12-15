# Notes

A lightweight, 100% offline Android notes app built with **Kotlin + Jetpack Compose** — featuring Markdown preview, note pinning, local SQLite storage, and an AES-256-GCM encrypted hidden vault with biometric unlock.

Zero `INTERNET` permission. Your notes never leave your device.

---

## Features

* **100% offline & private** — no network permission, no cloud sync, no trackers. Everything lives in local SQLite.
* **Fast writing & Markdown preview** — clean editor with instant Markdown rendering, search, pinning, and delete/restore.
* **Encrypted hidden vault** — protected with **Android Keystore (`AES/GCM/NoPadding`, 256-bit)**, revealed only through a configurable search trigger and unlocked via **Android Biometric** authentication.
* **Backup & portability** — built-in Import / Export so you always control your data.

---

## Download

Grab the latest signed APK from the [Releases](https://github.com/meow-dot-py/notes-android/releases/latest) page.

---

## Tech Stack

* **Language / UI:** Kotlin, Jetpack Compose (`compose-bom:2025.05.00`, Material 3)
* **Storage:** Local SQLite (`SQLiteOpenHelper`)
* **Security:** `AndroidKeyStore` (`AES-256-GCM`) + `androidx.biometric`
* **Targets:** Android 8.0+ (`minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`)

---

## Building

Requires **JDK 17** and **Android SDK Platform 36**.

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Build release APK (uses keystore.properties if present, otherwise debug signing)
./gradlew :app:assembleRelease
```

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## License

MIT — Copyright (c) 2026 Johann 'M' Nestorida. See [LICENSE](LICENSE).
