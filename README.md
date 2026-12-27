# PrismCut for Android

PrismCut is an independent tablet video editor. It uses AndroidX Media3 for playback and export, with a custom OpenGL color pass. It has no affiliation with Blackmagic Design. Native project extraction is experimental and limited to simple video cuts.

Version 0.26.0 is an experimental personal build. Keep your original footage and review exported movies before relying on them.

## Installing PrismCut 0.26.0

Install over the signed 0.25.0 build. Keep the existing app data and your original media. The separate PrismCut Next test build is superseded and does not share app data with this release.

## New in 0.26.0

- Start an empty project with Add media. Once editing, tap **+ Add** beside the timeline ruler. Choose Append for the end, Insert at the playhead or Overlay above the main picture. The Layers page preselects Overlay. Pick device files, stock, existing project media or camera. Audio recording remains in More and Audio.
- **Library → Stock** opens the media browser. Tap the provider name to switch services, then search. On Pixabay, tap Photos to choose Illustrations, Vectors or Videos. Vector search imports the image rendition, without editable vector paths.
- **GIPHY** searches G-rated GIFs and plays looping MP4 previews. Use the source button to open the GIF on GIPHY. The app does not cache GIFs or import them into projects. See [GIPHY integration guidance](https://developers.giphy.com/docs/api/best-practices/).
- Under **More → Settings → Stock media & sounds → Pexels**, leave the field blank to check a saved key, or paste a replacement and tap Test and save. This makes the [documented](https://www.pexels.com/api/documentation/) single-photo nature request with the raw Authorization header, bypassing cached search results. The app checks encrypted storage after a successful photo search. A failed network test keeps the previous key. A passing test does not verify video access.
- Live provider access needs personal credentials. Tests use sample responses and simulated Android layouts.

## New in 0.25.0

- **Home** opens recent projects and history. **More** opens a searchable sheet with media, editing, project and studio shortcuts. Search can continue into the Library. The Library header opens Stock or Sounds directly.
- **Text → Style → font name → Search Google Fonts** renders visible family names in their own typefaces. Small name-only subsets are cached separately. Selecting a family saves the full font for editing. Local font search terms and project text stay on the device. Google receives the visible family names.
- **Library → Stock** displays two to four columns. Select Videos and use Preview for streaming, seeking or pausing before inserting a clip. Use + for a direct import. Pexels uses its v1 video search route with a legacy fallback, accepts supported Vimeo media URLs and prefers smaller MP4 previews. Pexels results expire after 30 minutes. Errors distinguish credentials, quota and connection failures.
- **Library → Sounds** searches Freesound for effects, music and loops by duration. Add a personal API key there or in **More → Settings → Stock media & sounds**. Results are restricted to CC0 metadata. Tap a creator to inspect the source. Play streams the preview. Add uses the available MP3 preview (32 MB limit), which may differ from the original in length or quality. Check source rights and service terms before publishing.
- Network searches send terms and filters to the chosen provider. Streaming transfers data before import. API keys stay in separate encrypted entries and are not sent to media hosts. Live searches and streaming require network access. The signed build was tested with fixtures, without personal provider credentials.

## New in 0.24.0

- Tap the logo to return home. Continue editing, start a new project or reopen recent projects. Version history retains the latest 150 saved states per project on this device. Choose a timestamp and restore as a separate project. Each committed edit queues a compressed snapshot. Playhead movement alone does not count. Keep the original media and fonts. Clearing app data removes local history.
- Swipe vertically below the timeline ruler to reach stacked overlays, titles and audio. Swipe horizontally to navigate time. Phone text editing puts font, size and fill first. Tap the font name for Google Fonts and imports. More controls live under Formatting and Track options.
- 305 Library entries. Try Animations for caption and marker punch-ins, or Tools to save a text style and reuse it across projects. The 53 new entries include 24 editable animated stickers, 16 color grades and eight camera moves. Punch-ins write editable framing keys and skip closely spaced cues.
- Piper now uses Sherpa's matching native runtime alongside the existing Java ONNX runtime. Check packaged dependencies with `python3 verification/native24.py path.apk` on a machine with readelf. Test actual speech output on device.

## New in 0.23.0

The Library has 252 entries, including 52 new cards.

- **B-roll**. Place the playhead on a main shot and choose Library → B-roll. Pick multiple files or pool sources in sequence. Twelve timing and layout choices add silent overlays on a free unlocked lane. Caption cues and Marker cuts use existing points from the playhead onward. Review placement before exporting. Use Replace shot to retain duration and framing, or Slip source to change the source start within a trimmed overlay.
- **Formats**. Choose a three-shot format even from an empty project. Select up to three sources, assign each slot and edit the three lines. The result is a separate 1080p project with timed titles, transitions and a marker per scene. Script to storyboard accepts up to 30 lines and cycles selected media. It uses existing footage without a generative service.
- **Captions and Social**. Apply twelve caption styles. Word highlighting needs timed words. Review recognition, fillers and highlight selection before publishing. Four aspect ratios offer fit or crop. Check framing and title positions manually. Find highlights uses motion and light, with no semantic scoring.
- **More → Drive & desktop**. Choose Save portable ZIP and select Drive in Android’s document picker if available. Confirm that the upload completes. Keep your device transfer code private and separate from the archive. Restore opens a new project. Nested shots carry their rendered media without live child links.
- The ZIP is unencrypted and includes full originals, the media pool, audio, project text, fonts and LUTs. Only transfer authorized media. Use your own trusted archives. Save the code before reinstalling or changing devices. The Android importer checks the manifest and media. It does not authenticate the browser HTML.
- Extract the project ZIP on desktop and open Edit.html locally in a modern browser. Keep the media folder beside it. Preview source footage, trim normal-speed shots, reorder or remove shots, then download the cuts JSON. In the matching original or restored Android project choose Apply browser cuts to a copy. Check absolute overlay, audio and title timing again. Browser codecs vary. Browser edits do not render effects, mix tracks or export the movie. This workflow is manual, without background sync or simultaneous editing.
- Local editing has no PrismCut export fee. Optional network services use their own accounts, quotas and terms. Check asset licensing, consent, claims, privacy and device export capability. No AI presenter, voice cloning or generative video service is included.

## New in 0.22.0

- **Narration on the timeline**. Narrate from Audio → Tracks or use Create narration on a text layer. New sounds get a selected teal A3 or higher clip. Drag the clip to move it, tap it for controls, or tap the track number to choose another lane. The editor shows one to three extra lanes depending on screen height. It zooms in for brief sounds. Compact landscape returns to the timeline after insertion.
- **Timing**. Narration starts at the playhead or the selected title's start. At the final millisecond, the editor backs up to fit the sound. Audio extending beyond the visual timeline is retained but only plays and exports up to the end of the picture. Move it earlier or extend the picture for the full recording.
- **Library** replaces Effects in the navigation bar. Search within the selected category or choose All. Hold a card to save or unsave it. Select Adjust effects for the detailed controls. Cards apply to the current shot, with Undo available. Presets replace shot effects. Color looks replace the active grade node. Transitions affect the entrance and exit of a shot. Use Edit to adjust duration.
- **200 entries** across tools, presets, editable titles, effects, stickers, transitions, animations, sounds and grades. Seven templates insert two editable text layers together. Single-title styles apply to the selection in Text and create a new title elsewhere. Stickers include 12 animated badges and 72 device emoji. Text animations apply to titles, stickers or captions. Camera animations use the start and end framing of a shot and leave existing keyframes intact.
- **Background remover** runs the bundled DeepLab model for supported subject classes, or keys green or blue. Overlays reveal lower layers. Main shots use a black, white, green or soft-focus backdrop. Cutouts work in SDR. The mask keeps matching subjects as a group and can miss fine edges. Preview can be slow.
- **Image enhancer** samples a photo or video to add an automatic grade, sharpening and noise reduction. This uses a free color node. Upscale frame 4× is a separate still operation.
- **Voice tools** work on the main clip, music or additional audio. Enhance voice applies dialogue focus, EQ and compression. Remove noise uses DTLN speech separation (mono speech at 16 kHz, source at least 16 kHz). Studio dialogue combines them. Reset clears speech processing and EQ. Speech separation can suppress music and affect voice timbre.
- **Extract audio** detaches a normal-speed video shot's audio onto the timeline and mutes the shot as one undoable edit. The audio references the source video, so keep that file accessible.
- The five featured tools run on the device without API keys or a subscription. Optional Piper voices and enhanced transcription models still require initial downloads.

## New in 0.21.0

- **Piper setup** now downloads a checksum-pinned ONNX model directly from Hugging Face. The build prepares pronunciation dictionaries and token tables in a separate ZIP asset so the device skips the old full model bzip2 extraction at 85%. Installation shows download, verification, pronunciation setup and completion. Installed voices are retained. For interrupted downloads, choose the voice again in Settings → Audio & captions → Offline speech. Downloads restart from the beginning. Keep 160 MB available for a voice or 410 MB for Whisper.
- **Settings** has an explicit Back button and a scrollable panel. Proxy manager opens a dedicated view for SDR video. The mixer, caption style and HDR shortcuts open their target tabs and prompt for media on empty timelines. More groups advanced controls under Studio tools. Effects, audio routing and project utilities have collapsible sections.
- **Text → Captions → Auto captions → Voiceover or audio track** transcribes an audio bed or music track with Quick or Whisper, aligning to edits, offsets and playback speed. New captions replace overlapping caption lines. Undo restores those lines. Review words at cuts and estimated timings.
- **Find words** searches all captions and jumps to a result. **Edit speech → Review filler words** lets you review common English and French hesitations detected in timed words before making a new project from the selected shot. The original stays intact. Recognition can omit fillers.
- **Captions → Style → Highlight spoken word** colors the current timed word during preview and movie export. Imported lines without word timing remain plain. SRT is text only.
- **Effects → Quick styles** applies eight editable looks including Clean detail, Analog print, Night glow and Dream haze. These replace shot effect settings and keep the color grade.
- Voice weights use csukuangfj/vits-piper-* repositories. The pronunciation asset is prepared from the upstream sherpa-onnx voice pack and eSpeak NG data. Run bash prepare-speech.sh when updating the speech components. All four models were checked with the Java installer and desktop voice synthesis. Physical tablet testing is still needed.

## New in 0.20.0

- **Add → Audio recorder** records standalone mono AAC takes at 48 kHz, with pause, level monitoring, playback, M4A export and insertion. Stop saves a take in the app. Export a copy before uninstalling. With a timeline, choose Voiceover to record against playback. Camera recording stays available separately.
- **Audio → Tracks → Narrate** opens a script editor for up to 1,200 characters. Choose Lessac or Ryan for US English, Siwis or Tom for French, then select speed. Piper renders a WAV locally using the selected ONNX voice and its pronunciation data. Android system voices are a separate explicit choice. Third-party Android voice installations and loose ONNX files are not imported.
- **Text → Captions → Auto captions** offers Quick (bundled Vosk) and enhanced multilingual Whisper Small int8. Enhanced mode runs two passes on main-video audio. It aligns Whisper words with Vosk timing where possible, estimating unmatched boundaries. Review names, quiet sections and timings. Longer clips may take time and need extra memory.
- **Settings → Audio & captions → Offline speech** downloads optional packs. Each Piper archive is approximately 68–116 MB from the sherpa-onnx GitHub releases. Whisper uses 376 MB from Hugging Face. Downloads are checksum verified before use. Audio and scripts stay on the device. Review each voice's MODEL_CARD and license before distribution.
- **Settings → Gemini** allows up to 128 requests. The default is 32 unless a limit was previously saved. The agent can adjust clip ranges, frame multiple shots, set caption styles and animate titles or captions. The four-minute timeout now resets on each request. Review partial work on network failure or timeout. Longer sessions may cost more and provider limits still apply.
- Gradle runs prepare-speech.sh for the sherpa-onnx Android library and Apache Commons archive dependencies. It retains the existing shared ONNX runtime for vision and speech. All four voice packs were extracted using the app installer and exercised with Whisper on desktop. Device-specific recording, native inference and live Gemini requests still need testing.

## New in 0.19.0

- **Add → Stock media** searches Pexels or Pixabay. Connect your own key in More → Settings → Stock media or when prompted. Keys use separate Android Keystore entries. The chosen provider receives your query. Search results are cached for 24 hours. Filter photos and videos by shape, or videos by length. Some filters operate on a page at a time. Tap a result for the original source or insert it at the playhead as a cut or overlay. Review the provider license before publishing. Downloads are limited to 512 MB per item and stored in app data.
- **Add → Record with camera** captures video with sound. Choose Flip or Script before starting. Set scrolling speed or mirror the script for glass. Tap the script while recording to pause or resume scrolling. Stop to insert, retake or discard. Open from Overlay for a layer instead. Camera hardware and permission support vary. Back up your footage before uninstalling.
- **Text → Captions** transcribes a shot or the main video timeline offline in English or French. Review the words, correct recurring mistakes across shots and regroup lines from Transcript & subtitles. Existing captions on shots with detected speech are replaced together in one undo step. Separate audio beds are excluded. Recognition uses the bundled Vosk models and depends on audio quality.
- Set fonts, fill and outline in Style. Motion now has independent entrance and exit durations for captions and titles. Position, subtitle files, advanced timing and nested tools are grouped into expandable sections.

## New in 0.18.0

- **More → Settings** separates app preferences from project controls. Set snapping, panning inertia, haptics, double-tap zoom, expanded sections, default title template and timing, transition timing, proxy playback, grade preview and scopes. Configure Gemini here, including an optional remembered key and a two, four or eight request limit. Choose a supported model and enable Remember key to save a credential. Leaving it off saves the model only.
- **Project settings** cover canvas, resolution, codec, frame rate, caption display, ripple and track visibility. Links open the detailed HDR, mixer, lock and caption tools. Clip controls stay in their respective workspaces.
- **Edit → Adjust** separates clip, motion, smart and advanced tools. Audio has Clip, Music, Tracks and Mix views. Layers has Track, Place and Cutout. Color separates Grade, Looks and Nodes. Tap the export arrow for Movie, Quality, Files and Still. Use More → Studio toolbar for advanced shortcuts.
- **Gemini drafts** add seven tools. The agent can inspect layer metadata, adjust title and caption geometry, position overlays, mix audio beds and music, set transform keyframes, copy color nodes to a range and configure output resolution and frame rate. It cannot start a render or access footage. Review the draft before applying. Existing text and media paths stay local. Model responses may vary and API use may incur charges.
- Try “Add two zoom keys to clip 1, starting at 100% and ending at 115%. Move title 1 to the lower third, set music to 25% with 40% ducking and set output to 1080p at 30 fps.”

## New in 0.17.0

- Phones show five shortcuts on Edit. Hold a main clip or tap Clip for trim, duplicate, transition, fit and delete. The full Studio toolbar remains in More. Tap an active tab to return to the timeline. Expand the sections marked + for advanced controls. On short landscape displays the timeline sits beside the viewer.
- Double tap a clip to zoom around your finger or return to fit. Pinch for fine control and flick to pan. In Layers, drag an overlay on its track. Movement stops at neighbors and respects locks. Undo restores the previous timing.
- Effects and Color → Auto enhance & shot match analyzes source luminance, contrast, chroma and neutral tones. It adds a separate grade node on each target. Match one shot to the previous source or the whole edit to the current source. SDR only. This estimates corrections from up to five samples per clip and does not analyze rendered grades.
- Audio → Balance volume or cut silence measures active mono levels. Balance targets roughly −18 dBFS RMS with a peak cap and a 150% maximum gain. This is a source estimate, not a loudness meter. Cut silence removes quiet stretches of at least 550 ms, keeping 100 ms before and 160 ms after active audio. Review the new single-shot project for missed quiet syllables. No transcription required.
- Text → Style → Templates has six more animated designs. The editing tools above run locally.

### Optional Gemini edit agent

Open the sparkle icon beside Export. Enter your own Google AI Studio key in the app, then type a Gemini model ID or tap List models from Google. Choose a model that supports function calling. The list includes generation models that may lack tool support. Remember key is optional. It encrypts the credential with a key in Android Keystore. Forget saved key clears it. Use a dedicated API key with usage limits. Client-side key use has risks even with encrypted storage.

Try “Switch to 9:16, split the first clip at 3000 ms, put a title saying Sunrise over the first two seconds and add a marker at the split.” Gemini receives your instructions and requested project metadata. It can inspect the draft, split normal-speed shots, add text or markers, set canvas ratio and change exposure, contrast, tint, saturation, warmth, zoom, gain, effects and fades. No footage, existing title text, transcript, filename or URI is supplied by the editor. It cannot see the footage. Review the exact tool results before applying. Close discards the draft. Undo rolls back the applied batch.

The online agent uses Google's GenAI JavaScript SDK in an isolated WebView. Android sends the SDK request bodies directly to Google's Gemini API over HTTPS and adds the key outside JavaScript. The request cap is selectable from 2 to 128, with a total tool budget eight times the request cap. Google API usage may be billed. Model listing makes a separate request. SDK files and dependency licenses are assembled by prepare-agent.py using hash-pinned packages from npm. Rebuilding from a clean checkout requires Python 3 and internet access. Run node verification/agent.cjs after assembly to test an SDK tool exchange with simulated responses.

## New in 0.16.0

- **Edit** opens a clean timeline. Tap Adjust for the clip inspector or More → Studio toolbar for all editing shortcuts. Tap Simple to return. Photo, grading, export and advanced tools remain in More.
- **Timeline** supports pinch zoom around your fingers. Drag the clip area to pan when zoomed, drag the ruler to seek, or use Fit to see the entire project. Text bars still move and trim directly.
- **Overlay** or **+** in the timeline gutter adds media at the playhead. Choose a video or photo from your device or media pool. The editor picks a free unlocked lane and keeps V1 intact. Overlays stop at the end of the sequence. Use Layers to select another lane.
- **Text → Style → Search Google Fonts** loads the Google Fonts website catalog on demand and refreshes it after a day when reopened. Search by family, category, script or designer. Tap to fetch a preview, then Apply. Saved shows downloaded fonts. The app uses Google's public metadata feed and CSS2 service, with no embedded API key. Only the chosen family and weight are requested for a preview. Search text, titles and footage stay local. The catalog format can change and some families lack compatible TrueType files. Local font imports remain available. Cached files are device-local.
- **Effects → Look** adds ten adjustable SDR looks. **Edit → Transition** offers eight more clip entrance and exit effects and duration control. These animate each clip's edges independently. Use the existing dissolve tools for overlapping shots.
- Portrait stacks controls under the viewer. Rotate back to see them alongside the viewer. In older notes below, Cut is now Edit → Adjust and Deliver is More → Export settings.

## New in 0.15.0

Back up projects before upgrading. Keep source files available. This is a prerelease for testing.

| Location | How to use it | Scope |
|---|---|---|
| Cut → Track locks and ripple | Enable ripple for contiguous V1 inserts, trims and deletions. Lock V1, individual overlays, titles, markers, music or the audio bed group. | Fixed timing remains the default. Locks protect saved lane content. Locked material beyond the new V1 end stays in the project but is clipped at playback and export. Global mixer settings, relinking and undo have separate behavior. |
| Cut → More → Auto reframe | Choose the project ratio first, then a subject class. Review the generated keys under Keys. | Offline DeepLab analysis, four samples per second on up to 60 seconds of unrotated SDR. Replaces camera keys and motion correction. Same-class subjects can swap. Gaps interpolate. Matching source and project aspect ratios leave no pan room. |
| Cut → More → Generate 540p proxy | Transcode the selected full source to a local cache file. Switch back to originals for grading, frame grabs and final review. | V1 SDR preview only. Movie exports use originals. Cache eviction falls back to original footage. No automatic proxy generation for other tracks. |
| Cut → Expand nested cuts in a copy | Select a rendered child and expand the current source trim to editable V1 shots. | Normal-speed V1 only. The original linked project remains available. Child overlays and outer effects do not transfer. |
| Text → animation | Apply bounce, spin, whip, drop, elastic zoom or drift to entrances and exits. | Shared preview and burn-in renderer. |
| Layers → Polygon mask | Switch between A and B. Track each separately. Adjust growth, easing, feather and inversion. | Two eight-point polygons per overlay. Both active masks intersect. Invert B for a hole. Review occlusions manually. |
| Layers → Merge | Add color dodge, color burn, divide, linear burn or inverse matte. | Existing graph limits and hardware constraints apply. |
| Audio → Live submix | Choose a source group, then send a percentage to another group before group processing. | One hop after source fader, before EQ. Check levels when summing. Requires supported live mix timelines. Isolated group exports exclude sends. |
| Deliver → Batch export projects | Select saved timelines and grant a destination folder. Keep the editor open for serial MP4 renders. | Stops on error or cancellation. Finished files stay in the folder. A failed copy can leave a partial file. No background resume. |
| Deliver → Export multitrack XML | Export an offline XMEML placement list for normal-speed V1, occupied video lanes, music and audio beds. Relink by filename. | No stills, source-camera audio track, titles, animation, effects or routing. Desktop import unverified. Import in PrismCut remains V1 only. |
| Deliver → HDR → Monitor | Fit the existing five-point PQ response with a meter. Save or load the correction and RGB gains for this display and mode. Recheck under the same viewing conditions. | Manual preview correction only. No display certification, gamut profiling or automatic meter interface. |

### Ripple boundaries

A normal-speed bed crossing a ripple is split at the edit. Timing changes can restart clip fades. Titles spanning a range stretch or shrink. Markers in a deleted range disappear. An unlocked overlay or soundtrack crossing the edit blocks the change. Lock it to keep its original timing. Separate disjoint edits may need individual operations. Equal-duration replacements and moves do not move other tracks. The track controls and the undo history are saved separately, with history confined to the open session.

## New in 0.14.0

- **Media pool → Select multiple shots.** Copy V1 shots to another project, duplicate, mute, delete or apply the current grade and LUT to selected shots. Paste before or after a shot or at the end. The clipboard lasts for this editor session. Other tracks and markers stay at their existing times.
- **Media pool → Relink source.** Reconnect a moved video or image across the open project. Use the same type and at least the original duration. The app checks duration and type but cannot identify unrelated replacement footage. Undo restores the previous link.
- **Text → Captions → Edit words and pauses.** Generate offline English or French captions in this version. Correct a word, keep selected words or remove gaps over 500 ms. Cuts create a new V1 project from the selected constant-speed SDR shot. Review cuts for missed speech. One-word display applies to timed lines. SRT export keeps phrases. Replacing a complete line discards its word timestamps. Older captions need retranscription for word timing.
- **Color → Curves.** Apply a master curve followed by independent R, G and B adjustments per node. Drag three points per channel. The reset button clears the selected channel.
- **Color or Photo → Preview.** Manual mode saves slider changes and waits for the viewer message or Play before refreshing. Automatic mode defers refresh until dragging ends. For frame capture wait for playback to be ready and visually confirm the frame. Long-press the PrismCut logo to review local diagnostics.
- **Keyboard.** J and L shuttle backward and forward. K pauses. Repeated presses increase the seek step up to 8×. Reverse and fast shuttle use stepped silent seeks, so actual speed depends on decoding. Left and right use the chosen output fps or 30 when set to Auto.

See [workflow coverage and limitations](FEATURES.md). Run the optional Mesa pixel checks from the repository root with `python3 verification/grade.py`.

## New in 0.13.0

| Tool | Workflow | Limits |
|---|---|---|
| Cut → Angles | Pick Sync by audio, select a reference and up to three other cameras. Review the proposed offsets, then use Live grid. | Compares the first 45 seconds in 10 ms steps within ±15 seconds. Requires distinct shared sound. It does not compensate for clock drift. All selected videos must cover the rest of the shot. Use fewer angles if hardware decoding fails. |
| Polygon mask | Set a seed, switch Tracking to Deform vertices and track in either direction. | Eight local motion estimates with translation fallback. Check occlusion, crossing edges and scene cuts by hand. |
| Custom graph → Merge | Select a video for B and enter the starting millisecond. Use different inputs on subsequent merges. | Silent, fitted to the frame, sampled at up to 1920 pixels on the long edge. The final frame holds. Extra decoding can stall playback. No guaranteed simultaneous input count. |
| Audio → Live submix | Turn on the experimental mixer and choose group processing. An internal eight-channel path sums four stereo pairs and applies each group's EQ and compressor before the stereo master. | Use mono or stereo clips with sound and audio lanes starting at zero. Delayed lanes and stills bypass the effect and require turning it off before exporting the mix. No hardware sends, routing between groups or surround output. |
| HDR → Monitor | Show the PQ patches and enter new meter readings after adjustment to see target errors. | Measured values are supplied manually. This does not certify display accuracy or test gamut. |
| Deliver → Read .prproj or .drp cuts | Import all original videos by unique filename first. Set the exact integer FPS for Resolve. Open a single simple sequence and confirm the proposed copy. | Experimental read-only extraction. One contiguous track of normal-speed video cuts. Skips effects and audio edits. Does not recreate bins, source timecodes, compound clips, grades, transitions or native exports. Review all trims. |

Format research for the import experiments includes [drpkit](https://higuchiki.github.io/drpkit/file-format/) and [Premiere XML object references](https://github.com/geekshootjack/re-prproj). The tests use artificial examples. Desktop interchange has not been validated.

## New in 0.12.0

| Where | How to use it | Limits |
|---|---|---|
| Cut → Angles → Live switch | Set sync offsets, choose A and B, then play. Tap each camera to mark a change. Undo removes the last mark. Apply commits the set as a single edit. | Both videos must cover the remainder of one normal-speed shot. Allow 80 ms between edits. Monitor audio follows A. Timeline audio follows the cuts. Dual hardware playback and sync accuracy vary by device. |
| Overlay → Polygon mask | Set a seed on a textured object. Track forward or backward. Correct a lost match with a new seed. | Moves the shape as a whole in 100 ms steps. Stops at an existing key, weak match, frame edge or 60 seconds. No automatic deformation or occlusion reconstruction. |
| Custom graph → Transform | Adjust branch rotation, position and scale. Set node keys at different times to animate. Load a key to edit it. | Continuous controls interpolate linearly. Static routing, inversion, bypass and blend mode remain unchanged between keys. Each graph still takes one video and optional stills. |
| Audio → Output processing | Select Master to process the combined signal in preview and export. Select a group for a processed M4A stem. Bounce to another group to hear it as a new track. | Group export ignores solo, mute and master gain. Bounce mutes the source group, clears solo and unmutes the destination. Changes to originals require a fresh bounce. There are no live group inserts or separate hardware outputs. |
| HDR → Monitor | Reset, display the five PQ patches, measure each in nits and enter readings left to right. Measure again to check the correction. | Preview-only interpolation within a limited response range. Peak output is limited by the display. Hardware tone mapping can shift the result. No certified calibration. |
| Deliver → Import timeline XML | Put matching files in the pool. Pick a legacy Final Cut XML file to build a new project with original camera sound. | One contiguous video track, normal speed, integer frame rates and unique media names. No separate audio edits, effects, grading, nested sequences or native DRP/PRPROJ files. Test relinking before relying on desktop interchange. |

## New in 0.11.0

- **Cut → Angles** shows frames from the pool at the playhead. Set Sync to the matching source time in milliseconds for each camera. Tap a camera to replace the rest of the selected normal-speed shot. Audio follows the cut. For continuous sound, separate the master audio and mute camera sound. Check that the new angle covers the whole interval.
- **Cut → Nest** renders another saved SDR project and inserts it as a clip. Open the child to make changes. Return to the parent via Projects and refresh each affected instance. Old renders remain in app storage for undo and snapshots. Allow room for the render and its copy.
- **Cut → Keys → Interpolation → Bézier** opens a timing curve option after the first key. Drag the handles and apply. The clip shares a curve across all animated parameters and intervals.
- **Overlay → Polygon mask** lets you drag eight vertices on the source frame, save keys at different times and adjust feathering or invert the result. Motion between shapes is linear. In a custom graph, select a Merge and choose **Use pool image as B** to stretch a still to the frame. Images are sampled at up to 2048 pixels on their longest edge. Reconnect B to switch back to another node.
- **Audio** assigns each source to Direct, Dialogue, Music or Effects. Adjust individual stereo mapping and balance, group gain, mute, solo and master level. The groups set gains before the mix. There are no independent hardware outputs or shared insert processors.
- **HDR** accepts three linear RGB readings for a neutral patch. This attenuates monitor channels to match the weakest reading. It does not characterize the panel, measure luminance or calibrate its transfer function.
- **Project exchange** saves a .prism snapshot and restores it as a separate project. Keep the installation, app data, child projects and original media. Uninstalling or clearing data loses the snapshot key. For another editor, export normal-speed V1 video cuts as legacy Final Cut Pro XML and relink by filename. Check the frame rate and trims. Audio, graphics, effects and stills do not transfer. Premiere and Resolve imports have not been verified.

## New in 0.10.0

See the [three-editor workflow audit](FEATURES.md) for a comparison with CapCut, Resolve and Premiere. Start in **Cut** and open the inspector. **Trim**, **Keys** and **Tools** are also available directly from the toolbar using the opposing arrows, diamond and three dots. Long-press an icon for its label. Duplicate a project under Tools before making large changes.

### Precision editing

- **Trim** offers slip, roll and slide with one or five frame increments based on output fps, defaulting to 30. Select normal-speed clips with enough unused footage. Snap attracts ruler seeks to cuts and markers. Join merges adjacent sections of the same source, keeping settings from the first shot.
- **Cross dissolve** draws extra source frames from the outgoing shot over the start of the next. Trim the outgoing end first. Use plain normal-speed SDR shots without edge fades. The silent overlay carries grade nodes, framing and rotation. It omits LUTs and specialized effects. Audio cuts directly. Reposition or remove the overlay in Layers if the cut moves.
- **Keys** animates the video composite beneath timed titles. Add a key at each position, then adjust scale, X/Y, rotation, brightness and exposure. Select an existing key to edit or delete it. The first key seeds the start of the shot. Splitting retains the source-time animation. Clear all keys to restore simple pan and zoom.
- **Tools → Track point** samples a high-contrast patch ten times a second and replaces the current camera keys. It stops on a lost match. Use an unrotated clip that fills the frame and check for drift. The 125% zoom leaves limited room for movement.
- **Reverse** creates a silent local H.264 clip from a selected 0.1–30 second source range. It uses 30 fps and at most 921,600 pixels with a 1280-pixel long edge. Playback length rounds to whole frames. It can take time on long-GOP footage. Undo restores the original.

### Audio, captions and color

- **Record voiceover** asks for microphone access after you tap the control. Use headphones. Recording starts at the playhead and saves a local AAC track when kept. Leaving the app stops recording. Preview latency can affect synchronization.
- **Find beats** uses A2 music, falling back to the current normal-speed video. Energy onsets can include speech or noise. Add markers or create a separate edit using A2 and successive muted shots. A short source can end before a beat.
- **Duck under captions** lowers A2 under timed dialogue even if subtitle burn-in is off. Generate or import captions first. **Transcript selects** builds a separate project from checked spoken lines. The original, overlays and additional audio remain in the source edit.
- **Effects → Skin-tone smoothing** uses a color-weighted edge-aware blur. Warm backgrounds can also be affected.
- **Deliver → Export EDL** writes a video-only CMX-style list of up to 999 normal-speed cuts with synthetic reel IDs and zero-based non-drop timecode. Match the selected frame rate in the receiving editor and relink by filename. Auto uses 30 fps. No effects, layers, sound or original camera timecode are transferred.

## New in 0.9.0

The toolbar groups source, edit, insert, marker and zoom actions. Long-press an icon for its name. The bottom row switches between eight workspaces. Use the panel icon beside the project name to reach the clip inspector. See [CapCut workflow coverage](CAPCUT.md) for the comparison and remaining gaps.

### Titles and subtitles

1. Place the playhead, open **Text** and tap **＋ Text**. Add line breaks or emoji. Tap the text itself to revise the wording. Select a different layer with the T number.
2. Choose **Style** for templates, fonts, emphasis, size, color, stroke, shadow, and background. Tap a color label to enter a hex value. Import a local TTF or OTF from the plus button beside the font family. Imported fonts stay in private app storage.
3. Drag in the viewer or use **Layout** for positioning, alignment, rotation, line spacing and wrapping. **Motion** sets entrances, exits and an optional end transform. The Text workspace draws directly over the viewer. Other pages and SDR movie export use the same drawing routine through Media3.
4. Drag a text bar to move it. Drag near either end on a wide bar to trim. Zoom in for short layers. **Time** also supports exact playhead edits, split, match shot, full timeline, duplicate, stack order, narration and delete. Text layers use absolute project time, so recheck timing after rearranging footage. Pre-existing shot titles remain editable in Cut.
5. Under **Text → Captions**, generate English or French captions or append a UTF-8 SRT starting at project zero. Cues crossing a cut are split and tied to the source ranges. Importing appends to existing captions. Style and burn settings apply across the project. Disable burn and hide titles to preserve HDR.

### Editing and audio

- **Cut** offers a two-second freeze at the playhead, horizontal and vertical mirroring, frame animation and transitions. Frame animation moves the whole composite including video overlays. The title track stays above it. Edge transitions work within the selected shot.
- **Auto highlights** scans the selected shot, ranks two-second excerpts for motion, contrast and exposure, and offers to create a separate project. The original edit is retained.
- **Audio** can extract a normal-speed shot's original soundtrack and mute the source. Pick a lane, then trim, split or duplicate at the playhead. Six sound effects are generated locally. Narration uses an installed offline Android voice. Files created for freeze frames and audio remain in private storage so saved edits can reuse them.
- **Deliver** adds 4:5, 4:3 and 3:2. After saving an MP4, select Share to open the Android chooser. The app does not request the INTERNET permission.

## Stability update in 0.8.1

- Color gestures keep their controls attached. Preview reconstruction waits for the gesture to finish, with a 120 ms delay to combine rapid adjustments. A cancelled wheel or curve drag restores its starting value. The preview limits intermediate resolution before applying effects. Movie export retains the requested resolution.
- The ESRGAN still tool captures up to 1280 × 720 or a portrait equivalent. The app releases playback during inference and streams the enlarged pixels to a temporary PNG in strips. Leave storage available and keep the app open during this step. The output is 4× the captured size.
- Oversized Neural 2× video inputs report an export error through the video processor. Use a source at most 2048 pixels per side, subject to GPU limits. Select normal rendering for larger inputs.
- Still repairs now keep every candidate patch inside the source, including selections close to the frame boundary.
- After a failure, open **Deliver → Local diagnostics** or long-press the PrismCut logo. Android 11 and newer can report recent process exit reasons. The app stores the latest uncaught Java stack trace and handled failure on the device. Native crashes may only produce a system exit reason. Copy report places the text on the clipboard. Nothing is sent automatically.

## New in 0.8.0

All new processing runs offline. Start with a few seconds of test footage. Neural rendering can be substantially slower than playback and can require hundreds of megabytes of working memory.

### Separate two speakers

Select a normal-speed V1 shot, then **Audio → Separate two speakers**. The app decodes the trimmed audio, uses TorchAudio Conv-TasNet trained on Libri2Mix to estimate two overlapping voices and creates two mono WAV tracks in private app storage. It mutes the original. Use each track’s level, EQ and compressor independently. Use Undo to restore the previous mix. The files are retained so project history can reference them. Allow roughly 4 MB per minute for the pair.

The model operates at 8 kHz and writes 16 kHz WAVs for compatibility. Expect telephone-like bandwidth. One second of overlap between four-second windows helps match the two outputs. Speaker numbering is arbitrary and can change after pauses. Music, similar voices, long silence and more than two people can cause leakage. The tracks stay at their original timeline positions after video edits. Check sync, particularly if the source starts with a delayed audio track.

### Generate a replacement region

In **Cut → Neural fill**, switch Fast fill to **MI-GAN**. Cover the object with a little margin. Keep the rectangle inside the source. Set both endpoints or tap Hold this position. The preview uses the existing fast estimate. SDR export uses the surrounding scene to generate a 512 × 512 patch each frame, then feathers it into the original at source resolution. This can invent objects and flicker. The mask follows a straight line. There is no automatic object segmentation in this pass.

### Reduce frame-to-frame variation

Turn on Neural 2× or MI-GAN and raise **Temporal stability** from zero. The export pass estimates local motion against the last reconstructed frame and limits history to the current neighborhood. It rejects large differences and resets on timestamp gaps. Reduce it if moving edges trail. Neural 2× still has a maximum input dimension of 2048 pixels per side. The temporal pass is optional and can significantly increase GPU time at 4K.

### Connect nodes

On an overlay, open **Layers → Routing → Custom graph**. Add a node, then choose its input from Source or any earlier node. To split, connect two nodes to the same input. Add Merge and choose its A and B inputs. Repeat as needed and select the final Output. The editor only runs nodes that contribute to that output. Bypassing a node forwards A. Deleting it redirects downstream consumers to A. The original Serial and A+B lists are retained separately. The custom graph has one media input per overlay, no feedback, no 3D tools and no Fusion file import.

### Monitor HDR and tag PQ exports

Enable HDR in Deliver with compatible footage, then tap **Monitor** to request HDR on a display advertising the required transfer. Reference patches and RGB gains affect monitoring only. Adjust gains with an external meter. Android and the panel can still tone map, limit brightness or change output with ambient light. The screen is not automatically calibrated. Project reload resets the monitor settings.

For PQ, enable **PQ metadata** and enter measured mastering display and content light levels. The exporter writes MP4 sample-entry boxes `mdcv` and `clli`, using P3 D65 or BT.2020 D65. Black level is in 0.0001 nit units. MaxCLL and MaxFALL are entered manually. Defaults are examples. The writer does not change HEVC SEI data or author dynamic metadata. Check for conflicting stream metadata externally. The app verifies the transfer and HEVC track after writing. Do not rely on this build alone for certified delivery.

## 0.7.0 tools

- **Audio → Neural separation** runs the two recurrent DTLN models locally before the channel strip. Choose Speech for the mono speech estimate or Residual to subtract it from each input channel. Duplicate a source on an audio track to mix them separately. Use audio sampled at 16 kHz or higher. Speech bandwidth is limited to 8 kHz. Expect leakage with music, reverb or overlapping talkers. This does not identify individual voices.
- **Cut → Neural 2×** applies a small 24-unit subpixel network to every exported SDR frame of the selected V1 shot. Input is limited to 2048 pixels per side. Set Deliver above the original resolution to retain the extra samples. For example, choose 1080p for a 960 × 540 clip. Preview skips this pass. The model predicts luma detail from a 3 × 3 neighborhood and retains interpolated chroma. It was trained on synthetic edges and waves. It can introduce ringing or flicker.
- **Cut → Neural fill** predicts RGB inside a movable rectangle from eight surrounding samples. Leave a margin around the object and keep the rectangle inside the source. Set start and end coordinates, or tap Hold this position for a stationary mask. Play from the start to evaluate motion. A seek or a speed change can affect timing. This small network learned lines and edges. Try a mark on a wall or a logo over sky. It has no scene understanding, temporal memory or automatic tracking and can smear texture or flicker.
- **Layers → Merge** forks the cutout into A and B. Use independent node lists for each path. Merge with B over A, Screen, Multiply, Add or B as matte. The Output list applies after the merge. For a selective brightening effect, keep A empty, add an ellipse and exposure to B and choose B over A. Serial uses A alone and keeps the remaining settings for later. This preset has one fixed fork and merge.
- **Deliver → Keep source HDR → HDR trim** adjusts linear exposure, BT.2020 saturation, peak and highlight roll-off during export. Peak uses thousandths of the linear range. With PQ, 100 means 1000 nits. HLG is relative. Matching BT.2020 transfer and HEVC are checked before copying. Use a separate HDR monitor and bitstream inspection for delivery. See the 0.8.0 section for static metadata and monitor controls.

The small video networks ship as GLSL. Run `python train_zoom.py` and `python train_fill.py` with NumPy to regenerate their weights. The trained shaders are already included in the repository. The DTLN models are fetched at build time with pinned hashes. The models run locally.

## 0.6.0 tools

**Offline captions** — Open Cut, select a video, then Inspector → Auto captions. Choose English (US) or Français for the original audio. First use extracts the selected model to internal storage. Allow space for both language packs and the rendered movie. Review recognition errors in Edit captions. Clear a line to delete it. Captions follow main-track trims, splits, speed changes and shot order. In Deliver, toggle burned captions or save a UTF-8 SRT. The recognizer works on one V1 shot at a time, before mixer effects. It does not transcribe overlay or soundtrack files.

**Dialogue focus** — In Audio, increase focus to emphasize the stereo center and reduce bass, high frequencies and low-level noise. It can attenuate off-center voices. It cannot separate speakers or remove centered music.

**Frame tools** — Pause on the desired frame and open Deliver. AI upscale runs the bundled ESRGAN model in overlapping tiles and saves a 4× PNG. It may invent detail and take minutes. Use Back to cancel. Remove object lets you mark a small rectangle and reconstruct it from surrounding texture. Try uniform backgrounds first. Both operations work on the preview capture, with its resolution limits, and leave the timeline and source unchanged. Neither provides generative video editing.

**Optical flow** — In Cut → Inspector, enable Optical flow to request one motion-compensated midpoint between adjacent source frames. Try 50% speed and Auto frame rate first. Local gradient estimates favor small motions. Large displacements, cuts, occlusions and fast pans can cause doubled edges or repeated frames. Actual cadence depends on Media3 and the encoder.

**Compositing** — Select an overlay under Layers. Add serial ellipse or box mattes, luma keys, exposure, saturation and Gaussian blur. Select a node, move it up or down, bypass it or delete it. Mattes multiply existing alpha after cutout. The layer can rotate independently. See Custom graph for branching.

**HDR preservation** — Deliver → Keep source HDR requests HEVC output from matching BT.2020 HLG or PQ sources. Disable overlays, burned captions and SDR effects. The app checks source transfer tags and rejects untagged/SDR output before copying it to the destination. A failed render may leave an empty destination. Preview defaults to SDR. Check the exported stream on a calibrated device.

## 0.5.0 tools

- **Cut → Layers → Track** selects the overlay lane shown on the timeline. Pick the next numbered track to stack an overlay. Higher tracks appear in front. Clips on the same lane cannot overlap. Turning off overlays hides all overlay lanes.
- **Layers → Cutout** applies a matte to the selected overlay. Put a background on V1, put a subject on V2 and choose Full frame, then Person. The bundled DeepLab v3 model runs on the CPU for every processed frame and keeps all instances of the selected category. It can miss hair, fine edges and small subjects. Increase Threshold for a tighter AI mask. Green and blue screen use a separate color key. This feature has no upload or sign-in step. The Google Fonts picker and optional Gemini agent use internet access. Android file providers can themselves use cloud storage, so select local footage for an entirely offline edit.
- **Effects → Motion** compensates for translation using sparse patch matching. Stabilize estimates global shake with a crop. Track center follows a textured patch at the center of the initial frame. Play from the shot start. Seeks can reset the estimate and results can drift. Noise reduction combines a spatial filter with a motion-gated previous frame.
- **Color → Import 3D LUT** reads normalized .cube tables with 2 to 33 samples per axis. The editor stores a private 8-bit copy, applies it after grading in the working RGB space and lets you mix the result. Test your LUT with a chart before delivery. No automatic log or camera conversion is applied.
- **Inspector → Speed ramp** changes from the initial speed to the chosen end speed in up to 32 intervals. Pitch preservation is requested. This retimes existing frames without generating intermediate ones.
- **Audio → Add audio track at playhead** stacks another file with independent positioning, fades, EQ, level and compression. Select an extra lane in Audio to display it below A1 and A2.

Start with a short 720p test. Concurrent decoder capacity, GPU memory and processor speed limit simultaneous effects and tracks. AI preview can run much slower than real time. If an effect fails, turn it off before retrying.

## Editing controls from 0.4.0

- **Cut → Inspector → Detect scene cuts** scans the trimmed source on the device. Try Balanced first. Review the proposed source times, uncheck unwanted changes and choose **Add markers** or **Split selected**. Undo reverses the batch. Start with markers if your shot already has fades or titles because splitting copies those effects onto each new shot.
- **Layers → Animate to end** now accepts intermediate keyframes. Seek inside the overlay, tap **Keyframe at playhead** and set its position, scale and opacity. Tap a listed time to return to a key. Ease slows at each key, Linear maintains a steady rate per segment and Hold changes values at the next key. The interpolation choice affects the entire overlay. Moving the overlay carries its keyframes along.
- **Color → Qualifier** combines hue, saturation and luma limits. To target bright regions, leave hue range at zero, raise Luma min and adjust Range feather. Invert for the complementary selection. The window still limits the result. Add a correction to the same node to see the effect.
- **Audio** has separate three-band EQ and linked compression for the selected V1 clip and the A2 bed. Start with Speech, then compare with Reset. The compressor needs both a threshold below zero and a ratio above one. EQ precedes compression, volume and fades. Leave headroom when boosting EQ or mixing sources.

Scene detection compares color distributions and pixel changes. It samples every 150 ms or more on longer material, with at most 1800 samples. It can miss brief shots and dissolves or flag fast motion. Confirm placement visually before committing a cut. Analysis can take time on long-GOP footage.

## Layer and effect controls

- **Cut → Layers → Place at playhead** puts a media pool item over the main edit. Import adds a V1 copy too. Remove that copy from the timeline if you only want the source in the pool. Pick **Full frame** for B-roll with uninterrupted V1 sound or **Inset** for picture-in-picture.
- Select an overlay from the list. Set the start position, size and opacity. Tap **Animate to end** to set a second transform. The default motion eases in and out. **Dissolve edges** fades the overlay into and out of the main picture. Use **Trim end here** or move the overlay to an empty position. It stops at the next overlay or the timeline end. V2 positions stay at absolute times when you trim V1.
- **Effects** changes the selected main shot. Combine blur, sharpening, glow, color fringing, pixelation and moving grain. **Reset effects** keeps your color nodes.
- **Audio** adds a paired fade to the selected shot's original audio independently of music fades.
- Compositing needs concurrent video decoding. If preview fails, disable V2 and compare. A disabled V2 track is omitted on export too.

## First edit

1. Open PrismCut in portrait or landscape on Android 9 or later. At 1000 dp or wider you can keep both side panels open. Start with a short local H.264/AAC MP4.
2. Tap **Import footage** and select one or more files. They appear in the media pool and on the timeline. Tap a pool entry or **Browse sources** to set in and out points. Append, insert at the playhead or replace the selected shot. Use the project name at the top to rename the edit, create another project or switch between saved edits.
3. Drag the playhead to a point inside a shot. **Split** makes two independently editable shots. **Trim in** removes the part before the playhead and **Trim out** removes the part after it. Use **Restore full length** to expose the entire source again. Moving or deleting a shot closes the gap. Scroll the tool row horizontally to reach the zoom and marker buttons.
4. Open **Inspector** in **Cut** for framing, rotation, shot length, speed, or a transition. Use Text for independent title ranges. Drag the ruler to seek when zoomed and drag the clip strip to pan. Tap a marker button at the same time position to remove the marker.
5. In **Color**, the numbered buttons select serial correction nodes. Each enabled node processes the previous result. Tap **＋** to add another stage, up to six. Start with white balance, then adjust contrast and the four color wheels. Release a slider or wheel to refresh playback. The scope menu offers a histogram, luma waveform, RGB parade and vectorscope. All sample the displayed preview. **Curves** gives you three draggable points. **Qualifier** restricts the current node by hue, saturation and luma. **Window** masks the inside or outside of a soft ellipse. **Bypass grade** switches the preview only. Export always includes all enabled nodes. **Copy** and **Paste** transfer the active node. **Apply grade to all shots** copies the entire chain.
6. In **Audio**, adjust the shot volume or mute it. Pick one music file for A2, position it at the playhead, then adjust its volume and fades. It plays once and stops at the end of the sequence or the file, whichever comes first.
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

- One base track with silent overlay lanes, source audio and additional audio tracks. Timed multiline titles can cross shots. Cross dissolves use a separate overlay.
- SDR H.264 or H.265 with AAC in an MP4 render. Codec and resolution availability depend on Android's decoders, GPU and encoder. 2160 is a requested short edge. Try 720p first. The preview uses a short edge up to 720 pixels and frame grabs use the displayed surface.
- The color wheels approximate lift, gamma, gain and offset with three tonal masks and a global adjustment. The histogram samples a downscaled surface. This is not a calibrated monitoring system.
- There is no BRAW pipeline, Fusion, Fairlight, rotational or planar tracking, individual instance masks, professional HDR mastering, shared cloud project library, or DRP and DRA exchange.
- Rendering runs in the activity. Cancelling or failing after selecting a destination can leave an empty document. Use a fresh name and verify the result.

## Build and test

Run `bash prepare-model.sh` from the repository root before building. It retrieves the vision and speech models, Vosk, JNA and LiteRT 1.4.0 Android libraries with pinned SHA-256 checksums. Gradle also runs it if files are missing. Bash, curl, sha256sum and Python 3.11 or 3.12 with venv and pip are required for initial setup. The script downloads ONNX Runtime for Android and MI-GAN, then converts the pinned TorchAudio checkpoint in a build-only Python environment. The APK includes the converted weights. These files are packaged into the APK. Optional Piper and Whisper packs are downloaded separately on the tablet.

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
