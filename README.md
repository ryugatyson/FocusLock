# FocusLock

A strict Android study timer that tracks study time, phone pickups, unlocks and timed doubt breaks.
Kotlin, Jetpack Compose, Room, Hilt. Status: Phase 1 (setup and database).

## Build
Open **Actions → Build debug APK → Run workflow** (it also runs on every push to `main`).
When it passes, open the run and download `app-debug.apk` under **Artifacts** (GitHub sign-in needed).

## Stable signing key (do this before keeping real study logs)
Without it, each build is signed with a new temporary key. Android then refuses to update the app,
and uninstalling it erases your logs.

In a GitHub Codespace terminal (runs in the browser):

    keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
      -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=FocusLock"
    base64 -w0 debug.keystore

Copy the output into **Settings → Secrets and variables → Actions → New repository secret**,
named `DEBUG_KEYSTORE_BASE64`. Then delete the file (`rm debug.keystore`). Never commit it.

## License
MIT
