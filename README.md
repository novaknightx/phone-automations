# Phone Automations

A lightweight native Android rule-based automation app built with Kotlin, Jetpack Compose (Material 3), Room, WorkManager, AlarmManager, and Play Services Geofencing. Designed to run rules automatically with **zero background polling** and **no foreground service**.

## Features
- **15 Triggers:**
  - **Time of day** (`AlarmManager.setExactAndAllowWhileIdle` — once, daily, or chosen weekdays, rescheduled on reboot)
  - **Charger** connected / disconnected
  - **Location** enter / leave geofence (100–1000 m radius, Play Services Geofencing, re-registered on reboot)
  - **Battery** low / okay
  - **Wi-Fi** connected (one-shot `WorkManager` `UNMETERED` constraint)
  - **Airplane mode** on / off
  - **Power saver** on / off
  - **Audio / Screen** (`HEADSET_CONNECTED`, `SCREEN_ON`, `SCREEN_OFF` — restricted by Android from static background receivers; runnable manually via **Run now**)
- **16 Actions** (executed in a short one-time `WorkManager` job):
  - Show notification
  - Set media volume (0–100%)
  - Set Do Not Disturb
  - Set ringer mode (Ring / Vibrate / Silent)
  - Set flashlight on / off
  - Wait (1–30 seconds)
  - Open web address (`http` / `https` only, with Android 10+ tap-to-open notification fallback from background)
  - Open app (by package name)
  - Open dialer (`ACTION_DIAL`, quick `112` option — never auto-calls)
  - Compose email draft (`mailto:`)
  - Set screen brightness (0–100%, requires Modify system settings)
  - Copy to clipboard
  - Speak text (`TextToSpeech`, shuts down cleanly after speaking)
  - Vibrate device
  - Play default notification sound
  - **SOS message** (never sends SMS automatically — always posts a `"Send SOS message?"` notification with Send/Cancel and a 60-second expiry, attaching the freshest cached location link if available)
- **Conditions & Templates:**
  - **"Only if"** time window (including overnight ranges like `22:00–07:00`) and weekday filter
  - **Library** & **Gallery** starter templates, **Activity log** (capped at 100 entries), **Settings** (permissions + OxygenOS background guide), and local JSON backup/restore via Storage Access Framework.
- **Lightweight Build:**
  - Release APK: **1.56 MB** with R8 minification and resource shrinking enabled (`minSdk 26`, `targetSdk 35`).

## Security Highlights
- `GeofenceReceiver`, `TimeAlarmReceiver`, and `SosActionReceiver` are `android:exported="false"`.
- SOS confirmation `PendingIntent`s use `FLAG_IMMUTABLE` with single-use confirmation IDs and a 60-second expiry.
- Web URLs allow `http` and `https` only; no `CALL_PHONE` or `READ_CONTACTS` permissions.

## Build & Test
Open `phone-automations` in Android Studio or run from PowerShell:
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```

Unit tests: **17 tests** across `NextRunCalculatorTest`, `Phase2LogicTest`, `Phase3LogicTest`, `Phase4LogicTest`, `Phase5AuditFixesTest`, `RuleCodecTest`, and `RulesUiControlsTest`.

## Companion Project
- **[shortcuts-studio](https://github.com/novaknightx/shortcuts-studio)** — Browser-based & Capacitor PWA visual shortcut builder.
