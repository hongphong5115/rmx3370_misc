#!/usr/bin/env bash
# Use a disposable debug key. The builder verifies the APK signature and compiles the test DEX.
set -euo pipefail

export ANDROID_JAR="$ANDROID_HOME/platforms/android-33/android.jar"
tools="$ANDROID_HOME/build-tools/34.0.0"
if [[ ! -s "$ANDROID_JAR" || ! -x "$tools/aapt2" ]]; then
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$ANDROID_HOME" \
    "platforms;android-33" "build-tools;34.0.0"
fi
test -s "$ANDROID_JAR"
test -x "$tools/aapt2"

# Match the local SDK layout supported by the project's build.py.
export ANDROID_BUILD_TOOLS="$RUNNER_TEMP/build_tools"
mkdir -p "$ANDROID_BUILD_TOOLS"
ln -s "$tools" "$ANDROID_BUILD_TOOLS/android-14"
export XPOSED_API_JAR="$RUNNER_TEMP/api-82.jar"
curl -fsSL --retry 4 --retry-all-errors -o "$XPOSED_API_JAR" \
  https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar
echo "f48c635f1c7469fdec0e00ad2ea0b7a6b2f5b55065784a35b7ca3a84615e8e25  $XPOSED_API_JAR" | sha256sum -c -

python3 modules/dev-agy/build.py
test -s out/com.realme.apk
test -s modules/dev-agy/build/test_dex/classes.dex
"$tools/aapt2" dump badging out/com.realme.apk > "$RUNNER_TEMP/badging.txt"
grep "^package: name='com.realme' " "$RUNNER_TEMP/badging.txt"

# Supply org.json to the desktop JVM only. The APK uses Android's implementation.
json="$RUNNER_TEMP/json.jar"
curl -fsSL --retry 4 --retry-all-errors -o "$json" \
  https://repo.maven.apache.org/maven2/org/json/json/20261213/json-20261213.jar
echo "a7c05b8479650a14f0cd84efc117682b942d911306960c078f4c4d2cfec31a5c  $json" | sha256sum -c -
cd modules/dev-agy
for suite in ConfigDataTest PolicyTest; do
  java -cp "build/test_classes:build/classes:$json" "$suite"
done
