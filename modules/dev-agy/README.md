# realme for Vector

Set a separate rotation rule for a video player, hide the navigation bar in a reader or assign a different shortcut to each bottom corner. These settings live in the `com.realme` module.

**App version** &nbsp; 1.3.0 (`com.realme`, version code `130`) · **Framework** &nbsp; Vector 2.2

**Target** &nbsp; realme GT Neo 2 (RMX3370RU) · realme UI 4.0 · `RMX3370_13.1.0.1100(EX01)`

[Download the APK](https://github.com/hongphong5115/rmx3370_misc/releases/download/v1.0.0/com.realme.apk) · [Check SHA-256](../../docs/VERIFY.md) · [All packages](../../README.md#packages)

## Where are the settings?

Open **realme** in the Vector module manager and choose the module’s settings. The [manifest](app/AndroidManifest.xml) disables the launcher shortcut by default, so the app can be installed without appearing in the app drawer.

| Section | Controls |
| --- | --- |
| Gesture | Left and right swipe shortcuts, long presses on the power button and dock, search button actions |
| System | Concurrent audio, the GT tile shortcut, split screen and floating windows |
| Display | Per-app rotation and system bars, clock color, launcher spacing and the About device card |

For an app-specific rule, check the global setting and the app override together. Change one setting at a time so you can identify the cause of a regression.

## Scope and permissions

The [declared scope](app/res/values/arrays.xml) includes Android, System UI, the launcher, Settings and the Google app. The manifest requests package visibility and declares the settings activity and card image provider. See [configuration](app/src/com/realme/config/), [settings screens](app/src/com/realme/ui/) and [framework integration](app/src/com/realme/xposed/).

## Build and test

Follow the [module build guide](../README.md) for the JDK, SDK and Xposed API prerequisites. From the repository root, run the following commands.

```sh
python3 modules/dev-agy/build.py
python3 modules/dev-agy/tools/run_tests.py --compile-only
```

The default output is `out/com.realme.apk`. The second command compiles the [tests](tests/) without running them on a phone. Running the test script without `--compile-only` transfers the test DEX to the selected ADB device and executes it there.

[Support](../../.github/SUPPORT.md) · [Report a security issue](../../.github/SECURITY.md) · [MIT License](LICENSE)
