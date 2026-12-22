# iPad workflow comparison

The reference is [DaVinci Resolve 21.1 Studio and iPad Features](https://documents.blackmagicdesign.com/SupportNotes/DaVinci_Resolve_Studio_21_Features.pdf), particularly its interface, panel, motion, neural processing, audio and codec tables. The M-series and A-series iPad columns differ. Several capabilities depend on Studio. The [reference manual](https://documents.blackmagicdesign.com/UserManuals/DaVinciResolveReferenceManual.pdf) covers desktop functions as well.

PrismCut 0.2.0 is a separate Android app. The table describes code paths and known gaps. Visual equivalence, real-time performance and tablet codec behavior have not been established.

| Workflow | Available in this build | Important gaps |
| --- | --- | --- |
| Workspaces | Bottom navigation for Photo, Cut, Color and Deliver. Top media pool, inspector, mixer and export controls | Different gestures, menus, panel placement, density and shortcuts. No external control surfaces |
| Project library | Multiple local autosaves and in-memory undo/redo | No Resolve project files, network library, cloud sync, relinking or shared edits |
| Photo | Import stills as shots, adjust framing and color, capture a displayed PNG | No RAW stills engine, image catalog, full-resolution photo processing or camera tethering |
| Media pool | Multi-select from the Android file picker, source in and out points, append, insert and replace | No proxy generation, synchronized source tape or production metadata workflows |
| Cut | Overview and detailed timeline, scrubbing, trim, split, move, duplicate, delete, timeline markers, speed and fades | One video layer. No stacked clips, synced multicam editing, full trim modes or live trim viewer |
| Titles and effects | Text on a shot, position and size, reframing and fade through black | No Fusion templates, advanced transitions, Resolve FX catalog or optical flow |
| Color | Serial chain of up to six nodes, per-node bypass, four tonal wheels, white balance, contrast, saturation, vignette and saved settings | Independent color math. No color-managed timeline, camera transforms, external LUTs, group grades or advanced routing |
| Secondaries | Three-point master curve, angular hue selection with feathering and a static soft elliptical window | No custom channel curves, full HSL keyer, polygon masks, tracking or Magic Mask |
| Scopes | Sampled histogram, waveform, RGB parade and vectorscope | Eight-bit preview samples. No reference monitor, calibrated IRE scale or HDR scopes |
| Motion and AI | Constant speed adjustment | No stabilization, shot matching, scene detection, neural tools or temporal noise reduction |
| Audio | Source volume or mute plus one music bed with timing and fades | No live recording, dialogue tools, multichannel routing or full mixer |
| Deliver | Android MP4 export with H.264 or H.265, AAC, requested frame rate limit, bitrate and output size | Hardware-dependent. No background queue, interchange, ProRes, BRAW, Dolby Vision or HDR mastering |

The original editing engine, app graphics, project formats and proprietary effects are not included. Similar control labels do not imply numerically identical grading or color output.
