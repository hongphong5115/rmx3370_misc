---
name: rmx3370-ex01-aio-xposed
description: >-
  Build, maintain, test and verify the RMX3370_13.1.0.1100(EX01) NoMount 2.4.1
  VFS modules (modules/realme-aio/, modules/noto-emoji-u18/) and the com.realme
  Vector 2.2 Xposed app (modules/dev-agy/) on any OS.
---

# RMX3370 EX01 modules and Vector app

Target: **realme GT Neo 2** (`RMX3370RU`, `RMX3370_13.1.0.1100(EX01)`, Android 13, API 33, realme UI 4.0) running `kernel_rmx3370` (SUSFS `2.4.0`, NoMount `2.4.1`), SukiSU Nova, ReZygisk and Vector `2.2` (API 102).

## 1. NoMount modules

### `modules/realme-aio/` (`2.0.1`)

Removes Soter, O1 video enhancement and Dolby system components through NoMount VFS.

- **Module structure.** Uses `skip_mount` with no `resetprop`, no bind mounts and no `action.sh`, `webroot/` or helper binaries. `post-fs-data.sh` installs all 33 rules (27 whiteouts and 6 XML redirects) via `nm rule add`. `service.sh` performs a single `ctl.stop` and `stop` pass without sleep loops, `settings put` or `pm`.
- **16 `MUST_KEEP` ELF paths.** Never globally whiteout these files; always clear them with `nm rule del`:
  - Soter HIDL client stubs: `/vendor/lib{,64}/vendor.qti.hardware.soter@1.0.so` (linked by `vendor.oplus.hardware.cryptoeng@1.0-service`; a global whiteout causes a 5-second crash loop, so hide them for UID >= 10000 with SUSFS `sus_paths`).
  - Dolby client stubs and AC3, EAC3 and AC4 MediaCodec decoders: `/odm/lib{,64}/vendor.dolby_v3_6.hardware.dms360@2.0.so`, `/odm/etc/media_codecs_dolby_audio.xml`, `/odm/lib/libstagefrightdolby.so` and `/odm/lib/libstagefright_soft_{ddp,ac4}dec_v3_6.so`.
  - Pixelworks Iris HAL libraries: `/vendor/lib{,64}/libpwirishalwrapper.so` and `/vendor/lib{,64}/libpwirisfeature.so` (`DT_NEEDED` by `vendor.qti.hardware.display.composer-service`; whiteouting causes a display composer bootloop).
  - Camera OZO and OMX VPP libraries: `/odm/lib{,64}/soundfx/libozoprocessing.so` and `/vendor/lib{,64}/libOmxVpp.so`.
- **Dual-inode `AudioEffectCenter`.** `/product/app/AudioEffectCenter` and `/my_product/app/AudioEffectCenter` are separate inodes on `EX01`; whiteout both.
- **Dynamic XML generation.** `customize.sh` temporarily runs `nm rule del` on the 6 XML targets before reading the stock ROM XMLs, validates line-count differences (Soter 4 to 25 lines, O1 1 to 10 lines) and preserves `0:0`, `0644`, stock SELinux contexts (`vendor_configs_file:s0`, `system_file:s0`) and stock `touch -r` timestamps.
- **Settings cleanup via VFS.** Removing `oplus.software.video.{osie,sr}_support`, `oppo.hdr.enhance.brightness.support`, `oplus.software.display.hdr_enhance_brightness_support` and `oplus.software.audio.{dolby,audioeffect}_support` from the redirected XMLs, together with whiteouting `AudioEffectCenter` and `vppservice`, removes O1 and Dolby entries from Settings without Xposed hooks.

### `modules/noto-emoji-u18/` (`2.057.2`)

- Pins four upstream Google Noto Color Emoji `v2026-09-24-unicode18_0` TTF files by SHA-256.
- Applies dynamic `3+N` NoMount rules (6 on `EX01`). `post-fs-data.sh` redirects the three `/system/fonts/NotoColorEmoji*.ttf` files. A bounded `boot-completed.sh` redirects `/data/fonts/files/*/NotoColorEmoji.ttf` and two GMS `Noto_COLR_Emoji_{Compat,No_Flags}*.ttf` overrides after user 0 unlocks, avoiding Android 13 FBE credential-encrypted lock during `post-fs-data`.

## 2. Vector app (`modules/dev-agy/`, `1.3.0`)

### Source layout (`app/src/com/realme/`)

- `config/`: `ConfigData`, `ConfigStore` (`XSharedPreferences`), `ActionCatalog`, `ActionSpec`, `BarPolicy`, `RotationPolicy` and `OtaBgProvider` (`com.realme.otabg`).
- `ui/`: `MainActivity`, `BottomSheetScaffold`, `ActionPickerSheet`, `DockSearchGeomSheet`, `OtaCardBgSheet`, `OtaBgImageStore`, `PerAppBlacklistSheet`, `PerAppRotationSheet` and `InstalledAppsLoader`.
- `xposed/`:
  - Core: `XposedInit` and `common/{ColorOs13Symbols,ProcessConfigCache,ReflectCache}`.
  - SystemUI: `SystemUiHook`, `TopShadeDragController`, `SystemBarsUiHook`, `ClockRedDigitUiHook`, `ActionExecutor`, `AppShortcutLauncher`, `CustomTileTrigger` and `ForegroundAppTracker`.
  - System Server: `SystemServerHook`, `WindowMultiTaskHook`, `Rotation180ServerHook`, `SystemBarsServerHook`, `MultiAudioHook`, `SystemAssistActions`, `SystemQuickActions` and `server/{AntigravitySdkCompatHook,InsetsStripper,Rotation180Reflect,ServerEnv}`.
  - Launcher, Settings, Google and app hooks: `LauncherHook`, `LauncherBottomSearchHook`, `LauncherClockWidgetHook`, `LauncherPageGapHook`, `LauncherReflect`, `SettingsHook`, `OtaCardSettingsHook`, `GoogleCtsHook` and `AntigravityAppHook`.

### Verified `EX01` hook signatures and limits

1. **Google dock search on `RMX3370RU`.** `OplusLauncher` (`BottomWidgetContainerView#inflateAndBindSearchBox`, `CommonUtils#getBottomSearchHeight`) checks `com.android.common.config.VersionInfo#isRussianVersion()`. Hook it to return `false` inside a `ThreadLocal` scope. `FeatureOption.isExp` is already `true` on `EX01`; do not add CN01 `isExp` overrides.
2. **Quick Settings search button (`id/search_button`).** Hook `com.oplusos.systemui.qs.helper.OplusQSGlobalSearchHelper#isSupportGlobalSearch(Context)` to return `true`, retain `OplusQSFooterImpl` via `WeakReference` and call `updateEverything()` and `updateQsSearchButton()` on live toggle.
3. **Power button long-press.** `EX01` uses `disable_google_asssist_power_wakeup` (three `s` letters, not CN01's `speech_assist_power_wakeup`). Hook `PhoneWindowManagerExtImpl#isSpeechDisabled()` to return `false` without root.
4. **Multi-window and floating windows.**
   - `OplusSplitScreenManagerService`: `isInForbidPackageList(String)` returns `false`, `isInForbidActivityList(Task)` returns `false` and `supportsSplitScreenWindowingMode(Task)` returns `true`.
   - `OplusZoomWindowManagerService#moveAllZoomTaskToBack(Task)`, `OplusZoomWindowConfig#isSupportZoomMode(String, int, String, Bundle)` and `OplusZoomWindowRUSConfigManager#isSupportZoomModeWithPolicyLocked(String, int, OplusZoomWindowRUSConfig)`.
   - `FlexibleWindow*` classes do not exist on Android 13 `EX01`.
5. **Vector `XSharedPreferences` contract.**
   - The manifest declares `xposedminversion=93` and `xposedsharedprefs=true`.
   - The UI writes `MODE_WORLD_READABLE` (`com_realme_prefs` via `.commit()`, falling back to `MODE_PRIVATE` on `SecurityException`) and broadcasts a payload-free `com.realme.ACTION_RELOAD`.
   - External storage must stay clean (`/sdcard/Android/data/com.realme` must not exist).
   - Limit scopes to the six non-GMS targets: `system`, `com.android.systemui`, `com.android.launcher`, `com.android.settings`, `com.google.android.googlequicksearchbox` and `com.realme`. Never include `com.google.android.gms`.
   - After uninstalling or renaming an Xposed package, swipe close and reopen Vector Manager so recommended scopes refresh.

## 3. Build, test and device checks

```bash
# Build NoMount modules (checks LF, sh -n, forbidden patterns and SHA-256)
python3 modules/realme-aio/build_aio.py       # -> out/realme-aio-v2.0.1.zip
python3 modules/noto-emoji-u18/build_emoji.py # -> out/noto-emoji-u18-nomount-v2.057.2.zip

# Build com.realme APK (security check, javac -Werror, d8 --release and apksigner verify)
ANDROID_BUILD_TOOLS=/path/to/build_tools python3 modules/dev-agy/build.py  # -> out/com.realme.apk

# Run unit tests on a connected phone via dalvikvm
ANDROID_SERIAL=<device-ip>:6666 ANDROID_BUILD_TOOLS=/path/to/build_tools python3 modules/dev-agy/tools/run_tests.py
```

- **Pre-reboot deployment.** Push module ZIPs to `/data/local/tmp/`, install them with `/data/adb/ksud module install /data/local/tmp/<zip>` and remove the temporary files. Install the APK with `adb install -r out/com.realme.apk`, check `pm list packages -U com.realme` (report any UID change so the owner updates SUSFS and HMA manually) and confirm scopes with `/data/adb/lspd/cli scope ls com.realme`. Never reboot autonomously over wireless ADB.
- **Post-reboot verification.** Confirm `realme_aio` (33 rules and 16 `MUST_KEEP` paths) and `noto_emoji_u18` (6 rules after unlock, `dumpsys font` `v2.057`), zero `soter`, `vppservice`, `dms360` or `AudioEffectCenter` processes or packages, healthy `cryptoeng@1.0-service`, zero Dolby or DAP chains in `audio_flinger`, intact `dualspk_support`, zero `RealmeTweak` exceptions in `/data/adb/lspd/log/modules_*.log`, zero `realme_aio` or `noto_emoji_u18` entries in `/proc/mounts`, zero `Settings.Global` entries and `/dev/__properties__/` reporting `bad_meta=0 overlaps=0 dead_bt=0`.
