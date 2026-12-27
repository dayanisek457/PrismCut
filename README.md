# PrismCut for Android

A touch-first video editor for phones and tablets running Android 9 or later. Trim a main track, stack overlays, record narration, style captions, grade footage and render MP4 files. AndroidX Media3 handles playback and export. Advanced effects depend on the GPU and available codecs.

**0.28.0 · Experimental** · [Get the signed APK](../../releases/tag/v0.28.0) · [Changes through 0.26](HISTORY.md) · [Testing](TESTING.md)

Back up your projects and keep original media available. Install the APK over the previous signed build. The ZIP is an alternative download containing the same APK. Start with a short 720p export and review it before committing a large project.

## Timeline repairs in 0.28

- Tap V1 or A1 to open the clip inspector. Drag a sound to change its start without moving the playhead. If the editor is preparing audio, tap Play once to queue playback.
- Choose **+ Add → Replace** to swap the whole selected clip. The incoming clip supplies its duration and settings. Undo restores the previous clip. Keep the originals.
- The image enhancer now protects deep shadows and bright areas and avoids automatic denoising or sharpening. Color presets enable the edited node. Use Undo to compare.
- For offset or short audio PrismCut prepares a temporary, timeline-length PCM track in the app cache. Unsupported media, low storage, audio longer than 30 minutes or timelines over two hours use the original mixer path. Allow extra free storage.
- On a muxing timeout, eligible SDR movie exports retry with separate audio and picture passes at the selected resolution. Leave the app open through both recovery stages. Recovery requires extra temporary storage. HDR and audio-only exports do not use this fallback.

## Make a first edit

1. Start a project and use **Add media**. Tap **+ Add** by the timeline for further edits. Append adds at the end, Insert splits at the playhead, and Overlay places a layer above existing footage.
2. Choose **Record** to turn camera and microphone on independently. Enable the microphone to use a scrolling script. At least one input must be active.
3. In **Library → Stock**, choose a provider. Set up your own API key in the app. No provider account is needed for local files.
4. Choose a GIPHY result, preview it and tap **Add GIF**. For an overlay, move the playhead inside existing footage first. Linked GIFs play as silent MP4 clips. A project stores IDs, so reopening, previewing and exporting require GIPHY access. A removed result may stop working.
5. Check the framing after changing aspect ratio. Tap Export and choose a new destination. Keep the editor open while rendering.

### Pexels diagnostics

Paste the raw key or the Authorization header into the Pexels setup dialog. The test requests one nature photo and saves the key only after a successful response. Leave the field empty to test a saved key. Compare the character count locally. Report the status and app version only. Never post keys, request headers or full URLs. [Provider documentation](https://www.pexels.com/api/documentation/)

## Build

Use Linux with JDK 17, Android SDK Platform 36, Build Tools 35.0.0, Bash, curl, sha256sum, Python 3.11 or 3.12 with pip and venv, and binutils. Set ANDROID_HOME. The first build needs internet and space for model downloads and conversion. Gradle invokes prepare-model.sh, prepare-speech.sh and prepare-agent.py for missing inputs.

```sh
python3 verification/release.py
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease
python3 verification/native24.py app/build/outputs/apk/release/app-release-unsigned.apk
```

Debug and unsigned builds do not upgrade the distributed APK. Use a separate device or profile for development. Sign your own release with a persistent private keystore outside this checkout.

## Project information

[Privacy](PRIVACY.md) · [Reporting problems](CONTRIBUTING.md) · [Security](SECURITY.md) · [Release checklist](PUBLIC_RELEASE.md) · [Third-party notices](app/src/main/assets/ThirdParty.txt)

PrismCut is independent of other editors and stock providers. Older workflow comparisons and release notes are historical. The repository has no project-wide license selected. The licenses in the assets folder cover their respective third-party components. Check permission for the footage, fonts, voices and other assets you publish.
