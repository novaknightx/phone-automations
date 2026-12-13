# Phone Automations

A lightweight native Android rule-based automation app built with Kotlin, Jetpack Compose (Material 3), Room, WorkManager, and AlarmManager. Designed to run rules automatically even when the app is closed — with **zero background polling** and **no foreground service**.

## Features (Phase 1)
- **Triggers:**
  - Time of day (`AlarmManager.setExactAndAllowWhileIdle` — once, daily, or chosen weekdays, rescheduled on reboot via `RECEIVE_BOOT_COMPLETED`)
  - Charger connected / disconnected (manifest-registered `BroadcastReceiver`)
- **Actions** (run inside a short one-time `WorkManager` job):
  - Show notification (title & message)
  - Set media volume (0–100%)
  - Turn Do Not Disturb on or off
  - Open web address (`http` / `https` only)
- **Screens:** Rules list, Rule editor, Activity log (newest 100 runs), Settings (permissions + OxygenOS background guide)
- **Lightweight build:** Minimal AndroidX/Compose/Room/WorkManager dependencies; release APK is **1.33 MB** with R8 minification & resource shrinking

## Build & Test
Open the folder in Android Studio or run from the command line:
```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease
```
