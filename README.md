# FocusLock

> **Put the phone down. Lock the screen. Let the clock run.**

FocusLock is a strict, native Android study timer built in Kotlin and Jetpack Compose that tracks actual study time, phone pickups, screen unlocks, and timed **Doubts** breaks—with database-locked session logs and Weekly, Monthly, and Yearly analytics.

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android%208.0%2B-34D399?style=flat-square" alt="Android 8.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?style=flat-square" alt="Kotlin" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose-12161C?style=flat-square" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/License-MIT-94A3B8?style=flat-square" alt="MIT License" />
</p>

---

## Screenshots

<p align="center">
  <img src="screenshots/01-timer.png" width="18%" alt="Focus Timer" />
  <img src="screenshots/02-doubts.png" width="18%" alt="Doubts Countdown" />
  <img src="screenshots/03-summary.png" width="18%" alt="Session Sealed Summary" />
  <img src="screenshots/04-analytics.png" width="18%" alt="Weekly Analytics" />
  <img src="screenshots/05-history.png" width="18%" alt="Study History" />
</p>

---

## How It Works

1. **Flat-to-Start Tracking:** Tap **Start Focus**, lock your phone, and place it flat on your desk. After 3 continuous seconds of stillness, a subtle buzz confirms your study timer has started.
2. **Real Distraction Detection:** Lifting/tilting the phone for more than 1.5 seconds logs a **Pickup** (filtering out desk bumps), and unlocking the screen immediately pauses the clock and logs an **Unlock**.
3. **10-Minute Doubts Gap:** Need to look up a concept or ask an AI? Tap **Doubts** within 30 seconds of unlocking—FocusLock automatically forgives the pickup and unlock required to press the button, pauses distraction penalties for 10 minutes, and alerts you when time is up (tracking any overtime until the phone goes flat and locked again).
4. **No End-Session Penalty:** Unlocking the phone just to tap **End Session** within 30 seconds is also forgiven so a spotless session can still score a clean **100**.
5. **Immutable Sealed Logs:** Ending a session writes your **Focus Score** (`0–100`) and locks the record at the SQLite database trigger level—completed sessions are permanently read-only.

---

## Key Features

- **Obsidian Chronograph UI:** Dark-mode-first interface with a 60-tick custom Compose Canvas dial, ambient state lighting (emerald for studying, amber for doubts, coral for distractions/overtime), and tabular numerals.
- **Session Sealed Summary:** Animated Focus Score gauge (*Elite / Sharp / Steady / Scattered*), 2×2 bento stat cards, and a chronological timeline of events (hiding forgiven events).
- **Weekly, Monthly & Yearly Analytics:** Browse past weeks, months, and years to see total study time, total unlocks, total pickups, doubt time, daily average, **active days used** (e.g., `5 / 7 days`), and a custom Canvas bar chart.
- **Complete Study History:** Browse all sealed sessions grouped by date and tap any card to reopen its full summary and timeline.
- **Built for Background Reliability:** Runs as an Android `specialUse` Foreground Service with guided first-launch setup for Notifications, Unrestricted Battery, and OEM Autostart (including Xiaomi / HyperOS).

---

## Focus Score Formula

$$\text{Focus Score} = \text{clamp}\left(\text{round}\left(\frac{100 \times \text{study}}{\text{study} + \text{doubtOvertime}}\right) - 5 \times \text{unlocks} - 3 \times \text{pickups},\; 0,\; 100\right)$$

- **90–100:** Elite
- **75–89:** Sharp
- **55–74:** Steady
- **0–54:** Scattered

---

## Download & Install

### From GitHub Actions (Current)
1. Sign in to GitHub and open the [**Actions**](../../actions) tab.
2. Open the latest green **Build debug APK** run.
3. Scroll to **Artifacts**, download `app-debug.apk` on your Android phone, and install it.

### First-Launch Requirements
- **Screen lock enabled:** Android requires an active PIN, pattern, password, or biometric lock to broadcast unlock events.
- **Xiaomi / Redmi / POCO (HyperOS / MIUI):** Use the in-app **Initial Setup** sheet (or the top-right gear icon anytime) to allow **Notifications**, set Battery to **No restrictions**, and enable **Autostart**.

---

## Tech Stack

- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3, custom Compose Canvas
- **Database:** Room (SQLite triggers for immutable locked logs)
- **Dependency Injection:** Hilt
- **Background Engine:** Android `LifecycleService` (`specialUse` Foreground Service), Accelerometer (`SensorEventListener`), `ACTION_USER_PRESENT` BroadcastReceiver
- **CI/CD:** GitHub Actions (automated cloud APK builds)

---

## Building Yourself

No local Android Studio setup is required—fork this repository and run **Actions → Build debug APK → Run workflow**.

### Keeping a Stable Signing Key (Optional)
Without a fixed debug keystore, each cloud run signs the APK with a temporary key, preventing in-place updates. To keep your study logs across updates, generate a keystore in a browser terminal (such as GitHub Codespaces):

```bash
keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=FocusLock"
base64 -w0 debug.keystore; echo
rm debug.keystore
```

Add the printed base64 string to **Settings → Secrets and variables → Actions → New repository secret** as `DEBUG_KEYSTORE_BASE64`. Never commit a `.keystore` file to the repository.

---

## License

Released under the [MIT License](LICENSE).
