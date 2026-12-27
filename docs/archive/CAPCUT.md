> Historical 0.9.0 comparison. See [current coverage](FEATURES.md) for the updated tools and limitations.

# Editing coverage in PrismCut 0.9.0

This audit follows CapCut's [Google Play listing](https://play.google.com/store/apps/details?id=com.lemon.lvoverseas&hl=en), [text editor](https://www.capcut.com/tools/online-text-editor) and [editing tools](https://www.capcut.com/tools/video-editing-software). These public lists vary by platform, release, account and region. They describe families of features. They do not enumerate every slider or asset. PrismCut is independent. The middle column describes implemented code paths. It does not certify performance on a particular device.

| Workflow | Available locally | Gaps and limits |
|---|---|---|
| Arrange, trim, split, merge | Media pool, insert, replace, trim, split, rearrange, duplicate, delete, single movie export, markers and two-scale timeline | No nested sequences, multi-select or reverse playback |
| Timing and retiming | 0.25–4×, stepped ramps, experimental optical flow, 2 s freeze frame with adjustable duration | No arbitrary speed graph or full speed range |
| Motion and transitions | Fit, crop to fill, rotate, mirror, pan and zoom, black and white dips, slides and zoom fade | Effects act on the two ends of a shot. No overlapping cross-dissolve or transition marketplace |
| Keyframes and stabilization | Overlay keyframes for position, size and opacity with three interpolation choices. Two-point title and frame animation. Translation stabilization | No universal keyframes, custom curves, rotation stabilization or 3D solve |
| Multi-track editing | Main footage, multiple silent overlay lanes with masks, keys and node effects, independently mixed audio, title layers | One selected overlay and one additional audio lane shown at once |
| Text, fonts and stickers | Multiline layers, imported TTF/OTF, families, emphasis, spacing, outline, shadow, opacity, box, rotation, wrapping, timing, drag positioning, seven styles and emoji stickers | Whole-layer styling. No per-word style runs, curved baselines or downloadable sticker catalog |
| Animation | Fade, rise, slide, pop and typewriter on entrance or exit. Animated position and size | No animated template marketplace or beat-synchronized typography |
| Subtitles and speech | Local English/French recognition, style, reposition, edit, import and export SRT. Synthesis with installed offline Android voices | No translation, voice cloning, word highlighting or bundled synthetic voices. Overlapping subtitle cues show the first active cue |
| Music and sound design | Import audio, detach audio from video, independent trim/split, six generated sounds, gain, fades, EQ, compression, speech isolation, two-speaker separation | No licensed music library, live microphone recording, beat mapping or automatic ducking |
| Cutouts and tracking | Chroma key and local semantic segmentation on overlays, moving rectangular fill, center translation tracking | No universal object selection or articulated person tracking |
| Automatic editing | Detect scenes. Build a separate chronological reel from visually active two-second sections | Motion and exposure heuristics cannot judge the story or transcript |
| Looks and effects | Color nodes, LUTs, scopes, filters, blur, grain, glow, sharpen, mosaic, chromatic fringe, noise reduction | No effects store or downloadable trending presets |
| Photo, covers and collages | Stills, PNG frame capture, manual composites and typography, 4× still upscale and patch repair | No dedicated collage templates, beauty, face or body reshaping |
| AI media generation | Local enhancement, separation, neural patch reconstruction, transcription and cutouts | No text-to-video, image-to-video generation, avatars or prompt-based image generator |
| Output | Six aspect ratios, H.264 and HEVC, 720p through 2160p short edge, requested frame limit through 60 fps, optional HDR preservation, Android share sheet, no watermark | Device codec limits apply. HDR has a restricted effect set and excludes composited text. No direct social account publishing |
| Templates, cloud and collaboration | Local autosave, title recipes, look presets, share a finished file | No cloud storage, shared edits, commercial asset feed, cross-device collaboration or service credits |

## Verification boundary

Unit tests exercise project migration, time mapping, camera interpolation and scene selection. Android simulation tests exercise a tablet layout, drawing, touch and undo. Physical playback, encoding, touch latency, specific OEM voices and long-form performance need device checks. See [TESTING.md](../TESTING.md).
