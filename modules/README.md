# Building the companion packages

Run commands from the repository root. Each build writes to `out/`. Choose the component you need.

## NoMount modules

Both builders run shell syntax checks and normalize line endings. On Linux they use `sh`. On Windows they call the WSL distribution named `realmeNeo2-ubuntu`. If that name differs locally, run the builders inside Linux.

```sh
python3 modules/realme-aio/build_aio.py
python3 modules/noto-emoji-u18/build_emoji.py
```

- [Core AIO](realme-aio/module.prop) packages the [audio and feature profiles](realme-aio/profile/). Check the selected changes to Soter, O1 Ultra Vision and Dolby Atmos first.
- [Noto Emoji](noto-emoji-u18/module.prop) fetches four font files on a cold cache. The [builder](noto-emoji-u18/build_emoji.py) checks pinned SHA-256 values and caches downloads in `out/cache/noto_u18/`.

## Vector app

The [app manifest](dev-agy/app/AndroidManifest.xml) targets API 33. The [builder](dev-agy/build.py) needs Python 3, a JDK supporting `javac --release 11`, Android SDK Build Tools, `android.jar` and the Xposed API 82 JAR. Use `ANDROID_HOME` or `ANDROID_BUILD_TOOLS`, `ANDROID_JAR` and `XPOSED_API_JAR` as needed.

```sh
python3 modules/dev-agy/build.py
```

The builder verifies the APK signature and compiles the test DEX. To recompile the tests after editing a test file, run `python3 modules/dev-agy/tools/run_tests.py --compile-only`. Omitting `--compile-only` runs the tests over ADB on the selected device.

## What CI runs

The [NoMount job](../.github/workflows/ci.yml) builds both ZIPs and checks the compressed data in each archive. The [Vector job](../.github/ci/test-app.sh) uses JDK 17, Android API 33 and Build Tools 34.0.0. It checks the debug APK and runs `ConfigDataTest` and `PolicyTest` on the JVM. The JSON library on the JVM classpath stays out of the APK.

These checks require no phone. Test installation and behavior on the target firmware separately. See [Comparing a local build](../docs/VERIFY.md#comparing-a-local-build) for differences in ZIP compression and APK signing.

[App features](dev-agy/README.md) · [Policy tests](dev-agy/tests/) · [Release files](https://github.com/hongphong5115/rmx3370_misc/releases/tag/v1.0.0)

[Toolkit overview](../README.md) · [Support](../.github/SUPPORT.md)
