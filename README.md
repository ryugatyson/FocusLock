<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="screenshots/logo-dark.png" />
    <source media="(prefers-color-scheme: light)" srcset="screenshots/logo-light.png" />
    <img src="screenshots/logo-dark.png" width="420" alt="FocusLock" />
  </picture>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.x-34D399?style=flat-square" alt="Version v1.x" />
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-0F172A?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Language-Kotlin-7F52FF?style=flat-square" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-12161C?style=flat-square" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/License-MIT-64748B?style=flat-square" alt="MIT License" />
</p>

<p align="center">
  <strong>Put the phone down. Lock the screen. Let the clock run.</strong>
</p>

FocusLock is a strict, native Android study tracker built in Kotlin and Jetpack Compose. It tracks genuine study time using motion and screen-lock signals, counts phone pickups and unlocks, supports flexible **Doubts** breaks, tracks upcoming exams and daily targets, and seals completed logs at the database level.

## Download

1. Open the [**Releases**](../../releases) page on your Android phone (Android 8.0 or newer — no GitHub account required).
2. Download the latest `.apk` file under **Assets**.
3. Tap the downloaded file to install FocusLock (if Android asks, allow installing apps from your browser).

**Quick First-Time Setup:**
- Make sure your phone uses a regular screen lock (PIN, pattern, password, or fingerprint) so FocusLock can tell when you lock and unlock your phone.
- When you first open the app, follow the 3 quick setup prompts (especially on Xiaomi, Redmi, POCO, Oppo, or Vivo phones) so your study timer keeps running smoothly in the background.

---

## Screenshots

<p align="center">
  <img src="screenshots/01-studying.jpg" width="27%" alt="Focus Timer (Dark)" />
  <img src="screenshots/02-doubts.jpg" width="27%" alt="Doubts Countdown (Dark)" />
  <img src="screenshots/03-summary.jpg" width="27%" alt="Session Sealed Summary (Dark)" />
</p>
<p align="center">
  <img src="screenshots/04-paused.jpg" width="22%" alt="Paused Distraction State (Light)" />
  <img src="screenshots/05-analytics.jpg" width="22%" alt="Weekly Analytics (Light)" />
  <img src="screenshots/06-exams.jpg" width="22%" alt="Exams & Daily Target (Light)" />
  <img src="screenshots/07-history.jpg" width="22%" alt="Study History (Light)" />
</p>

---

## How It Works

1. **Flat-to-Start Tracking:** Tap **Start Focus**, lock your phone, and place it flat on your desk. After 3 continuous seconds of stillness, a subtle vibration confirms your study clock has started.
2. **Real Distraction Detection:** Lifting or tilting your phone for more than 1.5 seconds logs a **Pickup** (ignoring accidental desk bumps), and unlocking the screen immediately pauses the timer and logs an **Unlock**—even if you unlock with a fingerprint in under 1.5 seconds.
3. **Flexible Doubts Breaks:** Need to look up a concept or clear a doubt? Tap **Doubts** and pick a timer on the spot (**5m / 10m / 15m / 20m**, or any custom duration from **1–180 minutes**). FocusLock automatically forgives the pickup and unlock made within 30 seconds of tapping Doubts, pauses distraction penalties, alerts you at time-up, tracks overtime, and auto-resumes studying if you lock the phone flat for 10 seconds.
4. **Fair Ending & Accidental-Tap Guard:** Unlocking just to end a session within 30 seconds is forgiven so a distraction-free session can score a clean **100**. Sessions under **60 seconds** are automatically discarded instead of cluttering your history.
5. **Immutable Sealed Logs:** Ending a session computes your **Focus Score** (`0–100`) and locks the record via SQLite database triggers so completed sessions and timelines remain permanently read-only.

---

## Key Features

- **Obsidian & Porcelain Themes:** Switch instantaneously between **Obsidian Chronograph** (dark) and **Porcelain Chronograph** (light) via an animated Sun/Moon toggle in Settings, complete with adaptive system bar icons and an Android Adaptive Chronograph Lock launcher icon (including Material You monochrome).
- **Focus Tab:** Custom 60-tick Compose Canvas chronograph ring with ambient state lighting (emerald for studying, amber for doubts, coral for distractions/overtime), tabular numerals, live counters, and a live lock-screen timer card with quick **Doubts** and **End session** buttons.
- **Analytics Tab:** Browse **Weekly**, **Monthly**, and **Yearly** stats—total study time, active days used (e.g., `5 / 7 days`), unlocks, pickups, doubt time, daily average, and custom Canvas bar charts—paired with a live pinned exam countdown, today's target progress, and active day streak.
- **Exams Tab:** Track multiple upcoming exams with countdown cards, pin your primary exam to sync with Analytics, and set your daily study target (`1h` to `8h`) alongside your consecutive-day streak.
- **History & Session Sealed:** Browse all locked sessions grouped by date and tap any card to open its animated Focus Score gauge (*Elite / Sharp / Steady / Scattered*), 2×2 stat grid, and chronological event timeline (hiding forgiven events).
- **Offline Data Ownership:** Export your full study history as **CSV** or **JSON** (including event logs) using Android's Storage Access Framework, customize haptics and Doubts alerts for quiet libraries, or perform a guarded **Reset All History** inside Settings.
- **Built for Background Reliability:** Runs as an Android `specialUse` Foreground Service with a guided setup sheet for Notifications, Unrestricted Battery, and Autostart.

---

## Focus Score Formula

$$\text{Focus Score} = \text{clamp}\left(\text{round}\left(\frac{100 \times \text{study}}{\text{study} + \text{doubtOvertime}}\right) - 5 \times \text{unlocks} - 3 \times \text{pickups},\; 0,\; 100\right)$$

- **90–100:** Elite
- **75–89:** Sharp
- **55–74:** Steady
- **0–54:** Scattered

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3, custom Compose Canvas
- **Database:** Room + SQLite immutability triggers (`focuslock.db`)
- **Dependency Injection:** Hilt
- **Background Engine:** Android `LifecycleService` (`specialUse` Foreground Service), Accelerometer (`SensorEventListener`), `ACTION_USER_PRESENT` BroadcastReceiver
- **Export:** Android Storage Access Framework (`CreateDocument` CSV & JSON)
- **CI/CD:** GitHub Actions automated cloud APK builds

---

## For Developers & Building Yourself

### Downloading Unreleased Builds (GitHub Actions)
Want the latest work-in-progress commit before it hits Releases?
1. Sign in to GitHub and open the [**Actions**](../../actions) tab.
2. Select the latest green **Build debug APK** workflow run.
3. Scroll to **Artifacts** and download `app-debug.apk`.

### Building Your Own Fork
No local Android Studio setup is required—fork this repository and run **Actions → Build debug APK → Run workflow**.

### Keeping a Stable Signing Key (Recommended)
Without a fixed debug keystore, each workflow run signs the APK with a temporary key, which blocks in-place updates. To preserve your logs across updates, generate a keystore once in a browser terminal (such as GitHub Codespaces):

```bash
keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=FocusLock"
base64 -w0 debug.keystore; echo
rm debug.keystore
```

Save the printed base64 string under **Settings → Secrets and variables → Actions → New repository secret** as `DEBUG_KEYSTORE_BASE64`. Never commit a `.keystore` file to the repository.

---

## License

Released under the [MIT License](LICENSE).
