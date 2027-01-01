---
name: rmx3370-ex01-aio-xposed
description: >-
  Build, maintain, test, and live-verify the RMX3370_13.1.0.1100(EX01) NoMount
  v2.4.1 VFS modules (modules/realme-aio/, modules/noto-emoji-u18/) and pure-EX01
  Vector v2.2 Xposed companion app com.realme (modules/dev-agy/) on any OS.
---

# RMX3370RU `EX01` Modules and `com.realme` Xposed Runbook

Target: **Realme GT Neo 2 (`RMX3370RU` / `RMX3370_13.1.0.1100(EX01)`, Android 13 / API 33 / Realme UI 4.0)** with `kernel_rmx3370` (SUSFS `v2.4.0`, NoMount `v2.4.1`), SukiSU-Nova, ReZygisk, and Vector `v2.2` (API 102).

## 1. NoMount VFS Modules

### `modules/realme-aio/` (`v2.0.1`) - Soter, O1 and Dolby Stripping
- **Zero-leak architecture:** `skip_mount`, zero `resetprop`, zero bind-mounts, zero `action.sh`/`webroot/`/`bin/`. All `33` rules (`27` whiteouts + `6` XML redirects) run via `nm rule add` in `post-fs-data.sh`; `service.sh` executes a single-pass `ctl.stop`/`stop` (no sleep loop, no `settings put`, no `pm`).
- **16 `MUST_KEEP` ELF `DT_NEEDED` paths (never global-whiteout; always `nm rule del`):**
  - Soter HIDL client stubs: `/vendor/lib{,64}/vendor.qti.hardware.soter@1.0.so` (linked by `vendor.oplus.hardware.cryptoeng@1.0-service`; global whiteout causes a 5s crash-loop — hide for UID >= 10000 via SUSFS `sus_paths`).
  - Dolby client stubs & AC3/EAC3/AC4 MediaCodec decoders: `/odm/lib{,64}/vendor.dolby_v3_6.hardware.dms360@2.0.so`, `/odm/etc/media_codecs_dolby_audio.xml`, `/odm/lib/libstagefrightdolby.so`, `/odm/lib/libstagefright_soft_{ddp,ac4}dec_v3_6.so`.
  - Pixelworks Iris HAL libs: `/vendor/lib{,64}/libpwirishalwrapper.so`, `/vendor/lib{,64}/libpwirisfeature.so` (`DT_NEEDED` by `vendor.qti.hardware.display.composer-service`; whiteouting causes display composer bootloop).
  - Camera OZO & OMX VPP libs: `/odm/lib{,64}/soundfx/libozoprocessing.so`, `/vendor/lib{,64}/libOmxVpp.so`.
- **Dual-inode `AudioEffectCenter`:** `/product/app/AudioEffectCenter` and `/my_product/app/AudioEffectCenter` are separate inodes on `EX01` — whiteout both.
- **Dynamic XML generation (`customize.sh`):** Temporarily `nm rule del` the 6 XML targets before reading stock ROM XMLs; validate line-count diffs (`Soter: 4..25`, `O1: 1..10`); preserve `0:0`, `0644`, exact SELinux context (`vendor_configs_file:s0` / `system_file:s0`), and stock `touch -r` mtimes.
- **VFS eliminates redundant Xposed hooks:** Stripping `oplus.software.video.{osie,sr}_support`, `oppo.hdr.enhance.brightness.support`, `oplus.software.display.hdr_enhance_brightness_support`, `oplus.software.audio.{dolby,audioeffect}_support` in XML + whiteouting `AudioEffectCenter` and `vppservice` removes O1 and Dolby from Settings automatically.

### `modules/noto-emoji-u18/` (`v2.057.2`) - Unicode 18.0 Noto Color Emoji
- Pins 4 upstream Google Noto Color Emoji `v2026-09-24-unicode18_0` TTF files by SHA-256.
- Applies dynamic `3+N` NoMount rules (`6` on `EX01`): 3 `/system/fonts/NotoColorEmoji*.ttf` in `post-fs-data.sh`, plus `/data/fonts/files/*/NotoColorEmoji.ttf` and 2 GMS `Noto_COLR_Emoji_{Compat,No_Flags}*.ttf` overrides via bounded `boot-completed.sh` after user 0 unlock (avoids Android 13 FBE CE lock during `post-fs-data`).

## 2. `com.realme` Vector Xposed App (`modules/dev-agy/`, `v1.3.0`)

### Source Layout (`app/src/com/realme/`)
- `config/`: `ConfigData`, `ConfigStore` (`XSharedPreferences`), `ActionCatalog`, `ActionSpec`, `BarPolicy`, `RotationPolicy`, `OtaBgProvider` (`com.realme.otabg`).
- `ui/`: `MainActivity`, `BottomSheetScaffold`, `ActionPickerSheet`, `DockSearchGeomSheet`, `OtaCardBgSheet`, `OtaBgImageStore`, `PerAppBlacklistSheet`, `PerAppRotationSheet`, `InstalledAppsLoader`.
- `xposed/`:
  - Core: `XposedInit`, `common/{ColorOs13Symbols,ProcessConfigCache,ReflectCache}`.
  - SystemUI: `SystemUiHook`, `TopShadeDragController`, `SystemBarsUiHook`, `ClockRedDigitUiHook`, `ActionExecutor`, `AppShortcutLauncher`, `CustomTileTrigger`, `ForegroundAppTracker`.
  - System Server: `SystemServerHook`, `WindowMultiTaskHook`, `Rotation180ServerHook`, `SystemBarsServerHook`, `MultiAudioHook`, `SystemAssistActions`, `SystemQuickActions`, `server/{AntigravitySdkCompatHook,InsetsStripper,Rotation180Reflect,ServerEnv}`.
  - Launcher / Settings / Google / App: `LauncherHook`, `LauncherBottomSearchHook`, `LauncherClockWidgetHook`, `LauncherPageGapHook`, `LauncherReflect`, `SettingsHook`, `OtaCardSettingsHook`, `GoogleCtsHook`, `AntigravityAppHook`.

### Verified `EX01` Hook Signatures and Pitfalls
1. **Google Dock Search on `RMX3370RU`:** `OplusLauncher` (`BottomWidgetContainerView#inflateAndBindSearchBox`, `CommonUtils#getBottomSearchHeight`) checks `com.android.common.config.VersionInfo#isRussianVersion()` -> hook to `false` inside a `ThreadLocal` scope (`FeatureOption.isExp` is natively `true` on `EX01`; never add CN01 `isExp` overrides).
2. **QS Magnifying Glass (`id/search_button`):** Hook `com.oplusos.systemui.qs.helper.OplusQSGlobalSearchHelper#isSupportGlobalSearch(Context)` -> `true`, hold `OplusQSFooterImpl` via `WeakReference`, and call `updateEverything()`/`updateQsSearchButton()` on live toggle.
3. **Power Button Long-Press:** `EX01` uses `disable_google_asssist_power_wakeup` (3 s's, not CN01's `speech_assist_power_wakeup`). Hook `PhoneWindowManagerExtImpl#isSpeechDisabled()` -> `false` (zero-root).
4. **Multi-Window and Floating Windows (`EX01` Android 13):**
   - `OplusSplitScreenManagerService`: `supportsSplitScreenByVendorPolicy(String, String, boolean)` (3-arg only; preserve `isSafeSenterUI(String)`), `isInForbidActivityList(Task)` -> `false`, `supportsSplitScreenWindowingMode(Task)` -> `true`.
   - `OplusZoomWindowManagerService#moveAllZoomTaskToBack(Task)`, `OplusZoomWindowConfig#isSupportZoomMode(String, int, String, Bundle)`, `OplusZoomWindowRUSConfigManager#isSupportZoomModeWithPolicyLocked(String, int, OplusZoomWindowRUSConfig)`.
   - `FlexibleWindow*` classes do not exist on Android 13 `EX01`.
5. **Vector `XSharedPreferences` Stealth Contract:**
   - Manifest declares `xposedminversion=93` and `xposedsharedprefs=true`.
   - UI writes `MODE_WORLD_READABLE` (`com_realme_prefs`, `.commit()` with `SecurityException -> MODE_PRIVATE` fallback) and fires payload-free `com.realme.ACTION_RELOAD`.
   - Zero external storage trace (`/sdcard/Android/data/com.realme` must not exist).
   - **Exact 6 non-GMS scopes:** `system`, `com.android.systemui`, `com.android.launcher`, `com.android.settings`, `com.google.android.googlequicksearchbox`, `com.realme` (never include `com.google.android.gms`).
   - **Vector Manager UI cache gotcha:** Swipe closed and reopen Vector Manager after uninstalling or renaming an Xposed package, or recommended scopes appear empty.

## 3. Build, Unit Test and Live Audit Commands
```bash
# Build NoMount modules (validates LF, sh -n, forbidden patterns, SHA-256)
python3 modules/realme-aio/build_aio.py       # -> out/realme-aio-v2.0.1.zip
python3 modules/noto-emoji-u18/build_emoji.py # -> out/noto-emoji-u18-nomount-v2.057.2.zip

# Build com.realme APK (no Gradle: security gate + javac -Werror + d8 --release + apksigner verify)
ANDROID_BUILD_TOOLS=/path/to/build_tools python3 modules/dev-agy/build.py  # -> out/com.realme.apk

# Run unit tests on connected device (dalvikvm)
ANDROID_SERIAL=<device-ip>:6666 ANDROID_BUILD_TOOLS=/path/to/build_tools python3 modules/dev-agy/tools/run_tests.py
```
- **Deploy pre-reboot (never auto-reboot over wireless ADB):**
  - Push module ZIPs to `/data/local/tmp/`, run `/data/adb/ksud module install /data/local/tmp/<zip>`, remove temporary ZIPs.
  - `adb install -r out/com.realme.apk`; verify `pm list packages -U com.realme` (report UID if changed for manual SUSFS/HMA hiding); verify scopes via `/data/adb/lspd/cli scope ls com.realme`.
- **Post-reboot audit:** Confirm `realme_aio` (`33` rules + `16` `MUST_KEEP`) and `noto_emoji_u18` (`6` rules after unlock, `dumpsys font` v2.057), `0` `soter`/`vppservice`/`dms360`/`AudioEffectCenter` procs/pkgs, healthy `cryptoeng@1.0-service`, `0` Dolby/DAP chains in `audio_flinger`, intact `dualspk_support`, `0` `RealmeTweak` exceptions in `/data/adb/lspd/log/modules_*.log`, `0` `realme_aio`/`noto_emoji_u18` entries in `/proc/mounts`, `0` `Settings.Global` leaks, and `/dev/__properties__/` `bad_meta=0 overlaps=0 dead_bt=0`.
