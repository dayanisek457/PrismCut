<p align="center"><img src="docs/mark.svg" width="82" alt=""></p>
<h1 align="center">PrismCut</h1>
<p align="center">A multitrack video editor for Android phones and tablets.</p>
<p align="center">
  <a href="https://github.com/dayanisek457/PrismCut/releases/tag/v0.32.0"><strong>Download 0.32.0 for Android</strong></a> ·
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

## Finding a tool

- **Layer order** — Tap an overlay in the timeline. Use **Forward** or **Backward** for one step, or **Order** to move it to the front or back. The top video lane renders first. Text remains above video.
- **Mask** — Select a clip or overlay and tap **Mask**. Pick a shape, drag in the preview to move it, or pinch to resize. Release to apply. An overlay reveals the clip below, while the main clip reveals black.
- **Motion** — Open **Effects → Motion** to stabilize video, reframe around a subject or follow a point. Tracking and reframing replace existing framing keys and accept clips up to one minute.
- **Library** — Browse 483 entries in 15 categories, including tools and online search shortcuts. Hold a card to save it. In Layers, presets, effects, masks and lighting apply to the selected overlay. Color and transitions affect the main clip.
- **More** — Search by task, such as “replace clip” or “lock track”. Use the Library search button under the results for individual assets.

## Editing tools

| Workspace | What you can do |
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
