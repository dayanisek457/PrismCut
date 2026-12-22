# PrismCut for Android

PrismCut is an independent tablet video editor. It uses AndroidX Media3 for playback and export, with a custom OpenGL color pass. It has no affiliation with Blackmagic Design. It cannot open DaVinci Resolve projects.

Version 0.3.0 is an experimental personal build. Keep your original footage and review exported movies before relying on them.

## New in 0.3.0

- **Cut → V2 Layers → Place at playhead** puts a media pool item over the main edit. Import adds a V1 copy too. Remove that copy from the timeline if you only want the source in the pool. Pick **Full frame** for B-roll with uninterrupted V1 sound or **Inset** for picture-in-picture.
- Select an overlay from the list. Set the start position, size and opacity. Tap **Animate to end** to set a second transform. The motion eases in and out. **Dissolve edges** fades the overlay into and out of the main picture. Use **Trim end here** or move the overlay to an empty position. It stops at the next overlay or the timeline end. V2 positions stay at absolute times when you trim V1.
- **Effects** changes the selected main shot. Combine blur, sharpening, glow, color fringing, pixelation and moving grain. **Reset effects** keeps your color nodes.
- **Mixer** adds a paired fade to the selected shot's original audio independently of music fades.
- Compositing needs concurrent video decoding. If preview fails, disable V2 and compare. A disabled V2 track is omitted on export too.

## First edit

1. Open PrismCut in landscape on Android 9 or later. At 1000 dp or wider you can keep both side panels open. Start with a short local H.264/AAC MP4.
2. Tap **Import footage** and select one or more files. They appear in the media pool and on the timeline. Tap a pool entry or **Source** to set in and out points. Append, insert at the playhead or replace the selected shot. Use the project name at the top to rename the edit, create another project or switch between saved edits.
3. Drag the playhead to a point inside a shot. **Split** makes two independently editable shots. **Trim in** removes the part before the playhead and **Trim out** removes the part after it. Use **Restore full length** to expose the entire source again. Moving or deleting a shot closes the gap. Scroll the tool row horizontally to reach the zoom and marker buttons.
4. Open **Inspector** in **Cut** for framing, rotation, shot length, speed, a title or a fade through black. Split a clip if the title should only appear for part of it. Drag the ruler to seek when zoomed and drag the clip strip to pan. Tap a marker button at the same time position to remove the marker.
5. In **Color**, the numbered buttons select serial correction nodes. Each enabled node processes the previous result. Tap **＋** to add another stage, up to six. Start with white balance, then adjust contrast and the four color wheels. Release a slider or wheel to refresh playback. The scope menu offers a histogram, luma waveform, RGB parade and vectorscope. All sample the displayed preview. **Curves** gives you three draggable points. **Qualifier** restricts the current node by hue. **Window** masks the inside or outside of a soft ellipse. **Graded / Original** switches the preview only. Export always includes all enabled nodes. **Copy** and **Paste** transfer the active node. **Apply grade to all shots** copies the entire chain.
6. In **Mixer**, adjust the shot volume or mute it. Pick one music file for A2, position it at the playhead, then adjust its volume and fades. It plays once and stops at the end of the sequence or the file, whichever comes first.
7. Select **Deliver**. Pick H.264 or H.265, a frame rate ceiling and a target bitrate or Auto. Pick landscape, vertical or square framing and the short edge in pixels. **Export movie** opens the Android file picker. Choose a new filename and keep the app open. The app writes a temporary MP4 to its cache and copies it to the destination. Leave space for both copies. Use **Save preview frame as PNG** for a still at viewer resolution.

The **Photo** page imports stills, resizes and positions shots, grades the current frame and saves a PNG at the displayed preview resolution. It shares the timeline with Cut.

Project metadata is saved in private app storage. Media stays at its original location. Moving a file, disconnecting storage or losing access to a provider may break a project. Clearing app storage or uninstalling erases the project library. Undo history is in memory. Exported movies in shared storage are independent of the project.

### Keyboard

| Key | Action |
| --- | --- |
| Space | Play or pause |
| Left / right | Seek by 33 ms |
| B | Split |
| M | Toggle a marker |
| Ctrl+Z / Ctrl+Shift+Z | Undo / redo |

## Current limits

- One main video or photo track, one silent overlay track, original audio, one music bed and a single-line title on each main shot. V2 shots cannot overlap each other. Main-track cuts have no cross-dissolve.
- SDR H.264 or H.265 with AAC in an MP4 render. Codec and resolution availability depend on Android's decoders, GPU and encoder. 2160 is a requested short edge. Try 720p first. The preview uses a short edge up to 720 pixels and frame grabs use the displayed surface.
- The color wheels approximate lift, gamma, gain and offset with three tonal masks and a global adjustment. The histogram samples a downscaled surface. This is not a calibrated monitoring system.
- There is no BRAW pipeline, Fusion, Fairlight, motion tracking, neural masking, professional HDR mastering, shared cloud project library, or DRP and DRA exchange.
- Rendering runs in the activity. Cancelling or failing after selecting a destination can leave an empty document. Use a fresh name and verify the result.

## Build and test

Use JDK 17, Android SDK Platform 36 and Build Tools 35.0.0. Open the root with Android Studio or set ANDROID_HOME and run the wrapper.

```sh
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

On Windows use gradlew.bat. A debug build has its own local signing identity. To create a personal release, use Android Studio's signed APK wizard or run `./gradlew assembleRelease` and sign the unsigned APK with your own persistent keystore. Keep that key private and back it up. Android requires matching signing identities for in-place updates. The signing key used for the initial personal APK is outside this repository.

The unit suite covers split timing, trim boundaries, selection, reordering, serialization, frame dimensions, node independence, bypass state, V2 placement, animation, fades and effects persistence. See [iPad workflow comparison](COMPARISON.md) for limitations by task. A device smoke test is described in [TESTING.md](TESTING.md).

## Design references

- [Blackmagic Design's iPad feature comparison](https://documents.blackmagicdesign.com/SupportNotes/DaVinci_Resolve_Studio_21_Features.pdf)
- [Ben Claremont's editing walkthrough](https://www.youtube.com/watch?v=SrJOE2pEp7A) for import, timeline cuts, sound, titles and delivery
- [Casey Faris's chapter outline](https://www.youtube.com/watch?v=MCDVcQIA3UM) for the separation of media, editing, color and audio workspaces
- [Media3 CompositionPlayer](https://developer.android.com/media/media3/transformer/compositionplayer) and [Transformer](https://developer.android.com/media/media3/transformer)

Concat and CapCraft were evaluated as reference projects. PrismCut uses an independent implementation. Third-party notices are in [app/src/main/assets](app/src/main/assets).
