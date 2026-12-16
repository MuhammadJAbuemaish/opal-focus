# OpalFocus — Android Screen Time & Deep Focus Blocker

An Opal-inspired native Kotlin + Jetpack Compose Android app built for **minimal battery drain** and **maximum protection**, with all Pro features unlocked completely free and 100% offline.

## Key Features
- **Zero-Polling Blocking Engine (`FocusAccessibilityService`)**: Listens strictly to `TYPE_WINDOW_STATE_CHANGED` events (no CPU-draining background loops) + `AlarmManager` exact schedule transitions.
- **Anti-Uninstall & Settings Guard (`FocusDeviceAdminReceiver` + `SettingsGuard`)**:
  - Disables normal app uninstallation via Android Device Admin.
  - Guards System Settings & Package Installer (English & Arabic UI labels) from disabling Accessibility, deactivating Device Admin, Force Stopping, or tampering with Date & Time during **Deep Focus**.
- **All Opal Pro Features Unlocked**:
  - **Focus Sessions** (Custom & Pomodoro timers, Block List or **Allow-Only Whitelist** mode).
  - **Difficulty Modes**: `Normal`, `Timeout` (30s cooldown + confirmation phrase), and `Deep Focus` (Hard Mode — zero early exit).
  - **Unlimited Recurring Schedules** (including overnight schedules such as `23:00 → 07:00`).
  - **Daily App Time & Open Limits** via `UsageStatsManager`.
  - **App Groups**, **Focus Score (0–100%)**, **Gem Tiers**, **Streaks**, **7-Day Insights**, and optional **PIN Lock**.

## Project Location & Setup
1. Open **Android Studio** -> **Open** -> select `C:\Users\muham\.gemini\antigravity\scratch\opal-focus`.
2. Let Gradle sync (AGP `8.7.3`, Kotlin `2.0.21`, Compile SDK `35`, Min SDK `26`).
3. Run on a real Android phone via USB (`Run 'app'`) or build an APK (`Build -> Build Bundle(s) / APK(s) -> Build APK(s)`).
4. Inside the app's **Shield** tab, enable:
   - Accessibility Blocking Engine
   - Device Admin (Anti-Uninstall)
   - Display Over Other Apps
   - Usage Access
   - Unrestricted Battery Mode (recommended on Samsung/Xiaomi/Oppo)
