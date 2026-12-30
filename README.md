<p align="center"><img src="docs/mark.svg" width="82" alt=""></p>
<h1 align="center">PrismCut</h1>
<p align="center">A multitrack video editor for Android phones and tablets.</p>
<p align="center">
  <a href="https://github.com/dayanisek457/PrismCut/releases/tag/v0.34.0"><strong>Download 0.34.0 for Android</strong></a> ·
  <a href="docs/BUILD.md">Build from source</a> ·
  <a href="docs/PRIVACY.md">Privacy</a>
</p>

![Android build](https://github.com/dayanisek457/PrismCut/actions/workflows/android.yml/badge.svg?branch=main)

PrismCut puts footage, titles, overlays and sound on a touch timeline. Edit local media without an account, record narration alongside your cut, and export an MP4 on the device.

## Get started

1. Install the signed APK from the release page on **Android 9 or later**. For updates, install over the existing app. Keep a backup of your project and its original files.
2. Start a project and choose **Add media**. Tap a clip to open its tools. Use **+ Add → Replace** to swap the entire selected clip.
3. Choose **Record** for a voiceover or camera take. Enable the microphone to use the teleprompter.
4. Open **Library** for effects, motion presets and captions. Review the timeline, then tap **Export**. Keep the editor open while it renders.

## Choose a workspace

Open **Home → Settings**. The choice stays on this device and leaves your edits and undo history intact.

| Mode | Best for | Layout |
| --- | --- | --- |
| Lite | Fast cuts and templates | Playback and editing share one row on portrait phones. Templates open directly from the bottom bar. |
| Balanced | Everyday editing | The default layout keeps transitions, effects and clip tools close to the timeline. |
| Studio | Precision work | A scrolling toolbar exposes trimming, keyframes and markers. Wide landscape tablets get a side dock. |

## Quick actions

Select a main clip and tap **Auto** in Lite or the **lightning bolt** by Export in Balanced and Studio. These actions run locally. Use **Undo** to revert a change.

- **Smart mask** lets you tap a person or object in the original frame. Tap **Apply** for color pop or **Reframe** to follow the selection. Under **Subject**, try color pop, spotlight, mosaic or a foreground lift. **Refine mask** adjusts strength, inversion, edge softness and threshold.
- **Smart reframe** follows the subject with editable camera keys. **Timeline → Vertical 9:16** changes the project canvas and reframes the selected clip. Check overlays after reframing.
- **Timeline → Smart finish** balances eligible ungraded shots and adds motion to unframed photos in one undoable edit. Choose **Balance shots** for color alone.

Subject tools work on SDR media and recognize 20 object categories. Touching subjects can merge and tracking can switch during crossings or cuts. Reframing accepts photos and up to 60 seconds of unflipped video without added rotation. Review the result before exporting.

## Finding a tool

- **Photos** — Tap a timeline photo. **Fit** shows the full image and **Fill** crops it to the frame at the default zoom. Tap **Duration** to set seconds. Use **Motion** for pan and zoom, or **Tools → Color** for grading.
- **Layer order** — Tap an overlay in the timeline. Open **Layer order** to move it one step or send it straight to the front or back. The top video lane renders first. Text remains above video.
- **Mask** — Tap a main clip and open **Tools → Mask**, or select an overlay and tap **Mask**. Pick a shape, drag in the preview to move it, or pinch to resize. Release to apply. An overlay reveals the clip below, while the main clip reveals black.
- **Motion** — Open **Effects → Motion** to stabilize video, reframe around a subject or follow a point. Tracking and reframing replace existing framing keys and accept clips up to one minute.
- **Library** — Browse 495 entries in 15 categories, including tools and online search shortcuts. Hold a card to save it. In Layers, presets, effects, masks and lighting apply to the selected overlay. Color and transitions affect the main clip.
- **More** — Choose Edit, Media, Timeline or Project, or search across all four by task, such as “replace clip” or “lock track”. Use the Library search button under the results for individual assets.

## Editing tools

| Area | What you can do |
| --- | --- |
| Timeline | Trim, split, reorder, lock tracks and animate with keyframes |
| Picture | Stack overlays, mask subjects, apply LUTs and adjust color curves |
| Sound | Record takes, mix dialogue and music, and generate narration with optional Piper voices |
| Text | Transcribe English or French locally, style captions and export SRT |
| Delivery | Choose a frame shape, resolution and hardware-supported H.264 or HEVC encoding |

## Before you rely on a render

This is a **prerelease**. Test a representative clip on your device before committing to a long edit. Codec support, available memory and temporary storage affect rendering. Verify the last frame and audio sync in the exported file.

Stock searches, online fonts, model downloads and the optional Gemini assistant use network services. Linked GIPHY media requires connectivity during playback and export. Check the permissions for any material you publish.

## Development

The Android app is written in Java using AndroidX Media3 and OpenGL ES. Build helpers live in [scripts](scripts). See the [build guide](docs/BUILD.md), [device tests](docs/TESTING.md) and [contribution guide](CONTRIBUTING.md).

[Report a security issue](SECURITY.md) · [Third-party notices](app/src/main/assets/ThirdParty.txt) · [Project history](docs/archive/HISTORY.md)

No project-wide open-source license has been selected. Third-party licenses apply to their respective components.
