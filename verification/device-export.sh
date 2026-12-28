#!/usr/bin/env bash
# Use a fresh disposable emulator. This test writes a temporary project in app storage.
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ANDROID_HOME:?Set ANDROID_HOME first}"
export PATH="$ANDROID_HOME/build-tools/35.0.0:$ANDROID_HOME/platform-tools:$PATH"
if [[ $(adb shell getprop ro.kernel.qemu | tr -d '\r') != 1 ]]; then
    echo 'Select a disposable Android emulator with ANDROID_SERIAL' >&2
    exit 1
fi
if adb shell pm path studio.prismcut | grep -q '^package:'; then
    echo 'Use a fresh emulator without existing PrismCut projects' >&2
    exit 1
fi
./gradlew :app:assembleDebug
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
jar="$ANDROID_HOME/platforms/android-36/android.jar"
javac -proc:none -cp "$jar:app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes" \
    -d "$work" verification/DeviceExport.java
adb install app/build/outputs/apk/debug/app-debug.apk
cd "$work"
cat > AndroidManifest.xml <<'XML'
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="studio.prismcut.test">
  <uses-sdk android:minSdkVersion="28" android:targetSdkVersion="35"/>
  <application android:hasCode="true"/>
  <instrumentation android:name="studio.prismcut.DeviceExport" android:targetPackage="studio.prismcut"/>
</manifest>
XML
d8 --min-api 28 --lib "$jar" --output . studio/prismcut/*.class
aapt package -f -M AndroidManifest.xml -I "$jar" -F probe.apk
aapt add probe.apk classes.dex
apksigner sign --ks "${ANDROID_USER_HOME:-$HOME/.android}/debug.keystore" \
    --ks-pass pass:android --ks-key-alias androiddebugkey probe.apk
adb install probe.apk
adb shell am instrument -w studio.prismcut.test/studio.prismcut.DeviceExport | tee result.txt
grep -q 'result=PASS' result.txt
