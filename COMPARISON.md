> Historical 0.9.0 comparison. See [current coverage](FEATURES.md) for the updated tools and limitations.

# iPad workflow comparison

The reference is [DaVinci Resolve 21.1 Studio and iPad Features](https://documents.blackmagicdesign.com/SupportNotes/DaVinci_Resolve_Studio_21_Features.pdf), particularly its interface, panel, motion, neural processing, audio and codec tables. The M-series and A-series iPad columns differ. Several capabilities depend on Studio. The [reference manual](https://documents.blackmagicdesign.com/UserManuals/DaVinciResolveReferenceManual.pdf) covers desktop functions as well.

PrismCut 0.9.0 is a separate Android app. The table describes code paths and known gaps. Visual equivalence, real-time performance and tablet codec behavior have not been established.

| Workflow | Available in this build | Important gaps |
| --- | --- | --- |
| Workspaces | Eight bottom workspaces and grouped icon controls | Different gestures, menus, panel placement, density and shortcuts. No external control surfaces |
| Project library | Multiple local autosaves and in-memory undo/redo | No Resolve project files, network library, cloud sync, relinking or shared edits |
| Photo | Import stills as shots, adjust framing and color, capture a displayed PNG | No RAW stills engine, image catalog, full-resolution photo processing or camera tethering |
| Media pool | Multi-select from the Android file picker, source in and out points, append, insert and replace | No proxy generation, synchronized source tape or production metadata workflows |
| Cut | Overview and detailed timeline, scrubbing, trim, split, move, duplicate, delete, timeline markers, speed and fades | No synced multicam editing, full trim modes or live trim viewer |
| Compositing | Per-overlay acyclic routing with shared inputs, repeated merges and blend modes, post-merge processing, serial matte and adjustment nodes, rotation, selectable overlay tracks with silent B-roll, inset, edge dissolves and multiple keyframes for position, scale and opacity with eased, linear and hold interpolation | No simultaneous lane view, curve editor for animation, multi-source node graphs, planar tracking or nested compositions |
| Titles and effects | English and French offline captions, SRT, styled animated multiline titles, reframing, zoom fade, slides and dips, Gaussian blur, sharpening, highlight glow, grain, pixelation and chromatic fringing | No Fusion templates, advanced transitions, Resolve FX catalog or text-guided video generation |
| Color | Serial chain of up to six nodes, per-node bypass, four tonal wheels, white balance, contrast, saturation, vignette and normalized 3D LUT import | Independent color math. No color-managed timeline, camera transforms, group grades or advanced routing |
| Secondaries | Three-point master curve, combined hue, saturation and luma selection with feathering and inversion and a static soft elliptical window | No custom channel curves, qualifier eyedropper or matte cleanup, polygon masks, tracking or Magic Mask |
| Scopes | Sampled histogram, waveform, RGB parade and vectorscope | Eight-bit preview samples. No reference monitor, calibrated IRE scale or HDR scopes |
| Motion and AI | 2× neural upscale with motion-compensated temporal filtering, moving rectangular MI-GAN fill, experimental optical-flow midpoints, stepped speed ramps, scene detection, CPU semantic cutout, chroma key, translation stabilization, center patch tracking and spatial/temporal denoising | No advanced scene reconstruction, shot matching, frame-accurate automatic conform, instance tracking or camera solve |
| Audio | Extraction, narration, sound effects, source gain, mute and fades plus multiple audio beds with timing and fades. Tracks have three-band EQ and linked peak compression | DTLN isolates mono speech and a residual. Conv-TasNet splits two speakers. No identity tracking across shots, live recording, multichannel routing or full mixer |
| Deliver | Linear HDR trim, monitor gains and patches, MP4 static PQ metadata, source HDR preservation and Android MP4 export with H.264 or H.265, AAC, requested frame rate limit, bitrate and output size | Hardware-dependent. No background queue, interchange, ProRes, BRAW, Dolby Vision or certified HDR mastering |

The original editing engine, app graphics, project formats and proprietary effects are not included. Similar control labels do not imply numerically identical grading or color output.

## Reading the 21.1 comparison by section

These are coverage notes for the linked document, not a feature count. A missing desktop capability may also be unavailable on iPad. Neither iPad hardware column is a specification for Android.

| Reference pages | What remains for a professional workflow |
| --- | --- |
| 3–4 | Test touch layouts and keyboard handling at multiple screen densities. Shared bins, offline media management, control panels and external monitoring remain absent. |
| 5 | The Cut layout separates the overview from detailed editing. The Color layout separates node selection from grading controls. Source tape, multicamera sync, advanced keyframes, remote grading and a stills gallery remain gaps. |
| 6 | SDR delivery uses tone mapping for HDR inputs. HEVC preservation checks BT.2020 PQ or HLG tags, with optional linear trim. No dynamic metadata authoring. |
| 7 | Local segmentation, speech recognition and 4× still and 2× video upscaling are available. Automatic reframing and face processing are absent. The hue qualifier and geometric mask rely on user settings. |
| 8–9 | Image effects address spatial filtering, channel offsets and texture. Still-image patch repair uses nearby pixels. MI-GAN generates patches independently. There is no long-range video reconstruction, optical simulation suite, restoration pipeline or plugin host. Audio lacks automation, sidechaining, bus routing and multi-person diarization. |
| 10 | Export relies on platform codecs. No licensed camera SDKs, professional mastering formats, network database, remote rendering or simultaneous multiuser editing. |
| 11–12 | Studio entitlements and chip-specific restrictions belong to Resolve. PrismCut has no tethered camera capture or camera control drivers. |

## Validation gates

Before using a project for delivery, compare on-device preview and decoded export at overlay boundaries and after seeks. Check time drift over longer edits and record hardware decoder limits. GPU effects change with resolution and precision. No comparative performance or quality advantage over another editor has been measured.
