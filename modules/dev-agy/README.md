# realme (`com.realme`)

Minimal, zero-root, zero-leak Xposed / Vector module tailored exclusively for **RMX3370RU (realme GT Neo 2) · realme UI 4.0 `RMX3370_13.1.0.1100(EX01)`**.

## Features
- **Gesture:** Independent left/right corner swipes, power long-press, Action Center search button (`OplusQSGlobalSearchHelper`), native Google Dock on RU (`VersionInfo#isRussianVersion`), dock size/position/scale, dock long-press, and native Circle to Search (`GoogleCtsHook`).
- **System:** Multi-app concurrent audio focus (`MultiAudioHook`), GT Mode tile long-press -> Battery Saver, unlimited floating windows, and force all eligible apps to support Split-Screen & Floating Window (`WindowMultiTaskHook`).
- **Display:** Independent Hide Status Bar / Hide Nav Bar + per-app rules + top-edge shade drag, OnePlus Red first clock digit (`#EB0028`) across StatusBar/QS/Lockscreen/AOD/Launcher widgets, About Device custom OTA card background via locked `OtaBgProvider`, collapse page dots & top gap, 4-way 180° rotation + per-app orientation overrides, and hidden launcher icon by default.

## Architecture & Security
- **Zero `Settings.Global` leaks:** Config is stored strictly in Vector's isolated `xposedsharedprefs` (`MODE_WORLD_READABLE` -> `com_realme_prefs`). Live updates commit to disk and send a payload-free `com.realme.ACTION_RELOAD` ping so hooked processes re-read their own isolated `XSharedPreferences`.
- **Zero GMS scope:** `xposed_scope` targets only `android`, `com.android.systemui`, `com.android.launcher`, `com.android.settings`, `com.google.android.googlequicksearchbox` (plus self `com.realme`).
- **Locked `OtaBgProvider`:** Requires `WRITE_SECURE_SETTINGS` plus runtime caller UID + `com.android.settings` check.

## Build & Test
```bash
set ANDROID_BUILD_TOOLS=C:\Users\phong\Documents\Antigravity\Android\build_tools
python build.py
python tools/run_tests.py
```
Outputs signed APK to `../../out/com.realme.apk`.
