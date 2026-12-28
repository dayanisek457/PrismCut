# Build PrismCut

Use Linux with JDK 17, Android SDK Platform 36, Build Tools 35.0.0, Bash, curl, sha256sum, Python 3.11 or 3.12 with pip and venv, and binutils. Set ANDROID_HOME. The first build needs internet and space for model downloads and conversion. Gradle invokes the preparation scripts in `scripts/` for missing inputs.

```sh
python3 verification/release.py
./gradlew lintDebug testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease
python3 verification/native24.py app/build/outputs/apk/release/app-release-unsigned.apk
```

Debug and unsigned builds do not upgrade the distributed APK. Use a separate device or profile for development. Sign your own release with a persistent private keystore outside this checkout.
