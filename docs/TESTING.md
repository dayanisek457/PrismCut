# Device test checklist

Run on a disposable install or a test device. Record the model, Android version, available free storage and input format. The JVM suite exercises edit decisions only. Check preview and encoding separately.

## Generate a short fixture

```sh
ffmpeg -f lavfi -i testsrc2=size=480x270:rate=24 -f lavfi -i sine=frequency=440:sample_rate=44100 -t 1.6 -pix_fmt yuv420p -c:v libx264 -preset ultrafast -c:a aac -movflags +faststart chart.mp4
adb push chart.mp4 /sdcard/Download/
```

## Acceptance checks

- Import the chart from Downloads. Confirm the player shows color bars, the pool has a thumbnail and there is a 1.6 second timeline.
- Seek near 0.8 seconds and split. Add a title on shot two and set saturation to −80. Seek back to shot one. It should remain colorful and untitled.
- Add a second correction node. Change exposure, bypass the node and check that shot two retains its first correction. Compare original and graded views. Undo and redo.
- Save a 720p landscape movie. Confirm H.264 video, AAC audio, both shots in order, and duration near 1.6 seconds. Check the title changes at the cut. Listen for gaps.
- Reopen the project after stopping the app. Check clip order and settings. Add an image, a second video and music. Repeat export with vertical framing.
- Repeat on the intended tablet with representative footage before attempting long or 4K projects. Check color, timing, sound sync, backgrounding and cancellation.

```sh
ffprobe -v error -show_entries stream=codec_name,width,height,duration -of json export.mp4
```

## Compositing regression

- Start with a ten-second V1 clip with visible motion and audio. Add a contrasting V2 source at two seconds and trim its end to six seconds. Confirm V1 sound continues and no V2 sound is audible.
- Set an inset to travel from left to right with a 500 ms dissolve. Inspect 1.9, 2.25, 4, 5.75 and 6.1 seconds in preview and exported H.264. Check for black frames during the gaps and compare with V2 disabled.
- Add a second overlay after a gap. Reopen the project and confirm both overlays retain their times. Try still overlays, portrait output, music and speed changes separately.
- Apply each main clip effect in isolation. Reset the effects and confirm the grade remains. Check original audio fades with a steady tone while the music track plays.

## 0.4.0 device checks

- Update over 0.3.0 with a saved grade and moving inset. Verify the project and source permissions survive. Play back before making a change.
- Use three contrasting two-second scenes. Run Balanced detection, review source times, add markers and undo. Repeat with splits. Verify duration and sound continuity. Cancel a long scan and resume playback.
- Add an intermediate overlay key at two seconds. Check Hold, Linear and Ease just before and after the key in preview and export. Move the overlay and check relative timing again.
- Grade a shot containing highlights and shadows. Raise Luma min and desaturate. Invert the qualifier and check the complementary region. Reopen to check persistence.
- Compare a stereo spoken clip with Speech and Reset. Adjust music EQ independently. Compare AAC export against preview, including a seek and mixed sample rates.

## 0.5.0 device checks

1. Enable airplane mode with media already on local storage. Use a contrasting background, a full-frame person overlay and Person cutout. Verify the background shows through in preview and exported MP4. Check hair and fast movement. Repeat with Green screen against a solid green background.
2. Place an overlapping inset on V3 and add audio at two different offsets. Verify z-order, mute behavior, stereo balance and sync. Check seeks before the first overlay and after its end.
3. Apply an identity cube and a red/blue swap cube separately. Compare the export with bypass at 0 and 100 percent mix. Test reopening after moving the original cube.
4. Track a textured center patch, then stabilize separately. Compare full playback and exported motion, and check for ghosting with denoise. Try a short speed ramp, split halfway and compare duration.
5. Record model, OS, memory, input codecs, resolution, decode failures, preview frame rate and render duration. Include a 16 KB page-size device when checking native library compatibility.

## 0.6.0 device checks

1. Enable airplane mode, import a short local clip in each supported language and generate captions. Correct one line and compare the SRT and burned result before and after a split and speed change. Test silence, missing audio and cancellation.
2. Check centered and panned dialogue, mono input and full bypass. Listen for changes to background music.
3. Save a frame normally and through ESRGAN. Confirm exact 4× width and height, inspect tile boundaries, then test cancellation. Mark a small object for patch repair. Compare pixels outside the rectangle.
4. Use a slow pan with a visible timestamp. Compare exported frame timestamps and image content at half speed with flow enabled and disabled. Inspect cuts, seeks and end of stream.
5. Apply two mattes, rotate a layer and swap blur and luma key. Test bypass, undo, project reopening and export.
6. Render a clean HLG clip and separately a PQ clip. Use ffprobe to inspect codec, pixel format, transfer and primaries. Confirm SDR input is rejected and check mixed transfer sources. Treat SDR preview as non-reference.

## 0.7.0 acceptance

- Test Original, Speech and Residual separately with mono 16 kHz, stereo 44.1 kHz and 48 kHz dialogue over music. Compare sync across splits, trims, seeks and the last word. Check export after cancelling midway.
- Enable Neural 2× on a 960 × 540 clip. Render at 1920 × 1080 and compare frame count, fine edges and color against the same shot with the switch off. Check portrait input too.
- Place Neural fill over a small mark. Inspect the first, middle and last frames in a normal-speed render with distinct start and end positions. Check the unmasked area and moving backgrounds for artifacts.
- Use a full-frame overlay with a masked, brightened B branch. Test every merge mode and 0 and 100 percent mix. Blur the merged output. Save, reopen and switch to Serial and back.
- Render matching PQ clips with a 1000-nit ceiling, then repeat with HLG and relative levels. Inspect HEVC profile, bit depth, transfer, primaries, HDR metadata and highlight behavior externally. Confirm mixed transfers and SDR effects are rejected.

### Development checks

A software GLES run on 12 shifted frames from the astronaut fixture measured mean squared RGB error of 83.86 with the 2× model and 86.47 with bilinear resizing after 2× box downsampling. For a synthetic green 20 × 20 obstruction on that sequence, full-frame error fell from 29.61 to 7.54 with a 28 × 28 fill. The speech models ran separately on a workstation using a 16 kHz recording mixed at equal RMS with noise and a synthesized melody. These checks cover isolated components. Tablet playback, thermals, codec support and exported file quality still need device tests.

## 0.8.0 checks

- With two voices overlapping in a normal-speed V1 shot, select Mixer → Separate two speakers. Listen to the two new tracks individually, particularly after silences and around 3-second boundaries. Check the original mutes, Undo, cancellation and reopening. Test delayed source audio separately.
- Select Neural fill, choose MI-GAN and place the mask around a small foreground object. Compare the fast preview with exported frames. Verify the feathered border, object coverage and temporal consistency through a pan. Compare Neural 2× with stability at 0, 40 and 80. Check high-contrast cuts, dropped frames and fast motion.
- Use Custom graph on one overlay. Feed two branches from a common matte, merge, then feed the result into a second merge with an earlier output. Switch the selected output. Delete, bypass, undo, save and reload. Check the preview and exported alpha against a contrasting background.
- Check HDR mode rejection on an SDR screen. On a compatible display use a colorimeter to measure each patch at a controlled brightness and record display and Android settings. Compare output video with monitoring gains changed. Confirm no patches or monitor corrections are baked in.
- For a PQ file inspect MaxCLL, MaxFALL, white point, primaries and luminance with ffprobe. Check HEVC bitstream metadata separately for conflicting values. Try invalid levels, HLG and mixed-transfer footage.

### Host results

The Java separation window and WAV writer ran on an equal-RMS mix of two recordings over 66,464 samples at 8 kHz. After matching the two output tracks to the reference voices, correlations were 0.982 and 0.983 with no clipped samples. This is one controlled example. MI-GAN inference was exercised on three positions of a rectangular mask. Software GLES checked patch placement, the preview gains shader, temporal acceptance of small differences and rejection of large differences. The MP4 writer was exercised on leading and trailing movie indexes and a repeated write. FFprobe read the static mastering and light-level fields on the 10-bit PQ fixture, and FFmpeg decoded identical frame hashes before and after tagging. No Android device or calibrated panel was available for acceptance testing.

## 0.8.1 stability

Run the optional simulated gesture suite with `./gradlew -I verification/gestures.gradle :app:testDebugUnitTest --tests studio.prismcut.SmokeTest`. It uses Robolectric 4.14.1 with API 34 at 1280 × 800. The test lays out the grading workspace, dispatches touch sequences to wheels, curves and sliders, and opens the other editing pages. It does not start hardware playback.

For device acceptance on the Oppo Pad 3 Pro, repeat drag, release, cancellation and rapid successive adjustments during paused playback. Check the graded preview against export after each gesture. Try both orientations of a high-resolution source, save and cancel a 4× still, then reopen the project and try the same controls. Check Local diagnostics after any app exit. A synthetic gesture test cannot validate the Android 17 driver.

The same API 34 touch regression test failed the pre-fix control attachment assertion and passed after the change. This reproduces the view lifecycle defect, without proving it was the only cause of an Android 17 app exit. A separate 5120 × 2880 RGB pattern was written with a 16 MB JVM heap and decoded with Pillow. All channels matched the original pattern pixel for pixel. This memory test covers only the PNG writer. The full editor, frame capture and inference runtime require additional memory.

## 0.9.0 editing checks

The optional API 34 suite also draws the Cut, Audio and Text workspaces, verifies the project name is visible, checks the Media3 caption bitmap before and after the cue, exercises animation presets, drags a title on the timeline and tests audio splitting. The regular suite covers title serialization, migration, SRT timing across cuts and speed changes, animated framing, output ratios and automatic highlights.

On the Oppo Pad 3 Pro, use a short disposable project for the following checks.

1. Open a 0.8.1 edit, confirm legacy titles still display, then add a two-line title with accents and an emoji across a cut. Try an imported font, stroke, background, animation and rotation. Compare a paused frame in Text, Cut and the saved SDR movie. Confirm transparency after the last frame.
2. Drag the selected title in the viewer, drag and trim its timeline bar, undo and redo. Rotate the device during a gesture. Check that the selected layer and project survive reopening. Try overlapping layers, then change their stacking order.
3. Import a UTF-8 SRT with a cue crossing a split. Modify the clip speed and verify source synchronization. Style and burn the cues, then export SRT. Disable burn and confirm the cues remain editable.
4. Insert a freeze at a non-keyframe, change its length, mirror the image and try each transition. Check clock and audio sync around the splice. Generate a highlights project and open the original again.
5. Extract audio, check for double sound, split and trim the new lane, mix two generated sounds and try an installed offline voice in airplane mode. Reopen and check all generated files.
6. Export a short portrait 4:5 file and a 16:9 movie. Check the resolution, audio and share chooser. Verify an incompatible HDR export explains which layers to disable. Repeat the color and upscaling tests above.

## 0.10.0 acceptance

1. Duplicate an older project. Slip a trimmed shot and roll its next edit. Slide a middle clip. Verify the total stays constant and an illegal trim leaves all source ranges unchanged.
2. Use short normal-speed SDR shots and a 500 ms dissolve. Inspect both sides, midpoint, exported frames, audio boundary and undo. Confirm the top layer is independently removable.
3. Place three camera keys. Drag each slider repeatedly, seek, split and reopen. Compare a saved movie at known timestamps. Track a contrasting patch, then test occlusion.
4. Reverse a short portrait clip with visible frame numbers. Verify descending playback and a silent export. Cancel a second job. Check undo, storage pressure and an unsupported encoder.
5. Deny microphone access and keep editing. Then allow it, record a voiceover with headphones, discard a take, keep another and verify synchronization. Background the app during a recording and check that capture stops.
6. Import click-track music. Compare the markers to audible clicks. Test caption ducking on playback and export, including seeking into a caption. Create a transcript edit and check original media ranges.
7. Import the EDL in a second editor at the chosen non-drop frame rate, relink and inspect cut positions. Test duplicate filenames and unsupported speeds.

## 0.11.0 acceptance checks on the Oppo Pad 3 Pro

1. Sync two recordings using a visible clap. Switch mid-shot and compare the cut, sound and total duration before and after undo and reopen. Try an angle that ends too early.
2. Nest a five-second child, shorten it and refresh. Check parent playback, seek and export. Attempt reciprocal nesting and verify rejection.
3. Animate scale between two keys. Drag both curve handles repeatedly and cancel, then apply. Stress the grading wheels and upscaling during the same session.
4. Put an overlay two seconds into a sequence. Move an inverted polygon between local times 0 and 1 second. Compare preview with encoded frames at project times 2, 2.5 and 3 seconds. Test a portrait PNG with transparency on Merge B for orientation, alpha and color.
5. Pan stereo dialogue, solo Effects, then mute Effects. Compare preview and MP4. Check for clipping at the loudest point.
6. Measure neutral patches with an external meter. Verify the monitor adjustments leave the output unchanged. Independently validate HDR metadata, peak response, gamut and transfer function before mastering.
7. Save a snapshot, edit the original, restore a copy and compare. Open XML in the destination NLE, relink, and compare every in and out frame.

## 0.12.0 device and interchange checks

- Use two recordings with a common clock and an audible clap. Confirm both monitors prepare, pause and resume. Mark three changes and discard. Repeat and apply. Check boundaries and undo. Background the app while monitoring and try a device with only one available decoder.
- Track an eight-point polygon over textured motion in both directions. Check endpoints against manual keys, test cancellation, then inspect an occlusion. Add two transform keys on a graph branch and compare scrubbed, playing and encoded orientation.
- Route one source to Dialogue and one to Music. Attach distinct EQ curves, export each group, and verify isolation, duration and starting gaps. Bounce Music to Direct and check that Music mutes. Listen for clipping and AAC priming delay. Compare the master M4A and MP4 soundtrack.
- Reset all monitor corrections. Log external meter readings before and after a PQ fit with adaptive brightness off. Verify the exported file remains unchanged. Record the panel, mode, brightness and ambient light.
- Test a 25 fps V1 sequence in Premiere and Resolve using legacy Final Cut XML. Match pool names, then compare every boundary and source frame. Separately try gaps, multiple video tracks and conflicting names. Keep original projects until relink and playback have been verified.

## 0.13.0 verification on the target tablet

1. Install over PrismCut 0.12.0. Check that existing projects still open. Relink a short XML timeline.
2. Test the same event recorded on four cameras. Compare suggested offsets against a clap. Check a repeated beat, silent input and unrelated recordings. Open two, three and four views. Monitor for drift and watch for decoder failures on resume.
3. Compare rigid and deformable mask keys on a turning subject. Inspect vertices where the subject disappears. Merge two separate videos into an overlay using two Merge nodes and check the last frame and seek behavior in preview and export.
4. Send two overlapping voices to the same group. Compare threshold response with separate groups, then test solo, mute and master limiting. Compare preview, MP4 and M4A and listen for clipping. Add a delayed track and confirm the bypass warning.
5. On a calibrated reference setup, independently measure the five PQ patches. Check reported errors with a calculator. This cannot replace a display characterization.
6. Import real single-track, integer-rate, cuts-only PRPROJ and DRP test projects whose files have unique names. Compare all source and edit boundaries with the desktop sequence, including nonzero first-frame timecode. Treat any differences as a failed conform.

## 0.27 release checks

- Install over the previous signed APK. Reopen an existing project. Toggle 16:9 → 9:16 → 16:9 rapidly while paused and while dragging grade controls. Compare exported geometry with the preview. Add and remove an overlay, rotate the device and repeat.
- Use Record with camera only, microphone only and both. Deny an input permission and retry. Confirm silent video has no audio track. Turn off mic while prompting and verify the script disappears. Review saved takes and camera rotation.
- Test Pexels with a known good key, reopen setup and retest the stored key. Search both photos and videos. Check invalid characters are caught locally. Keep credentials out of screenshots.
- Insert a linked GIF on an empty timeline and overlay another inside a clip. Reopen the project and export online. Disconnect, confirm recovery messaging, reconnect and retry. Verify project JSON contains service IDs instead of signed media URLs.

## 0.28 regression checks

1. Place an eight-second photo on V1. Add stereo audio of three seconds. Drag its start from zero to 2 s. With the cursor unchanged, press Play during preparation. Repeat at 1.99, 2 and 2.01 s. Listen for gaps, drift and channel changes through the end. Repeat with a trimmed WAV, AAC, narration and a second overlapping track.
2. Tap V1 then A1 next to a cut. Check Clip tools and selection. Replace from the picker, bin, stock and camera. Check the original is restored by Undo. Lock V1 and verify replacement is refused.
3. Apply a color preset to a disabled node and a creative filter to the same still. Compare no effect, preview, export and reopened project. Test a screenshot, a night scene, and a backlit portrait. Run python3 verification/grade.py with Mesa EGL and GLES available.
4. Export the same project in SDR and check the whole last second with audio. Verify the combined MP4, including channel placement, orientation, duration and the final frame. Cancel each pass separately and check temporary files are removed.

## 0.29 · Photo export and automatic color

- Use the same portrait photo three times, four seconds each. Add two titles and a short Piper take at 4.2 seconds. Play across the start and end of speech. Export SDR, check the last frame at 12 seconds and verify silence outside the take. Test cancellation while mixing and encoding.
- Apply auto enhance on the middle shot. Compare it with both neighbours. Repeat the command and check the node count stays constant. Save, reopen and undo. Compare the rendered result with the preview.
- Change to a processed audio clip, mixed video timeline or HDR export. Verify that the exported track retains the audio effects.

## 0.30 · Independent audio export

- Reopen the three-photo project without playing it. Pan the Piper recording to the right, enable voice enhancement, add a second sound and trim the timeline so the second sound falls outside it. Export in SDR. Expect mixing, picture encoding and MP4 assembly. Check that the first sound stays on the right, starts at 4.2 seconds and ends at 5.3 seconds.
- Repeat with a normal-speed video between the photos. Test both a silent video and one with sound. Check that the main track and speech are mixed together. Cancel during audio preparation and retry.
- Use a disposable project with an unavailable sound. Confirm the error names the sound and its start time. Confirm the application never retries through the old audio-only Transformer pass.
- HDR, audible speed changes and supported live submix sessions retain the integrated encoder. Test these separately on hardware.

## 0.31 · Overlay order, masks and effects

1. Overlap three clips. Move the lowest one forward once, to the front and back again. Check the preview and the MP4 at the overlap. Undo, redo, reopen and check dates and trim ranges. Repeat with an occupied lane containing a later clip and with a locked middle lane.
2. Open **Mask** on an overlay. Invert a circle, feather its edge and reposition it with a drag. Pinch to resize. Cancel a drag and verify that nothing changes. Check a rotated split and a star. Confirm only the overlay changes. On the main shot, confirm that the removed region appears black.
3. Apply a lighting preset to an overlay, then adjust warmth and position. Verify a separate main-track setting survives. Compare directional blur on vertical and horizontal edges. Skin smoothing should preserve the surrounding overlay transparency.
4. Choose **Effects → Motion** on a short SDR video. Test stabilization from the beginning, then separately test subject framing and point tracking. Review the keys and exported picture through occlusions.
5. On a phone, use **Library → Browse** to find masks. Save a card, clear search and reopen Saved. Confirm thumbnails, overlay opacity and track labels remain readable.

## Timeline and export regressions

Run `bash verification/device-export.sh` with a fresh emulator selected by `ANDROID_SERIAL` and the standard Android debug signing setup. The script installs a debug editor and a separate instrumentation APK. It exports three one-second stills, a zoom transition, overlapping titles and a half-second WAV at 1.2 seconds. It reopens the MP4 and requires audio and video tracks within 120 ms of three seconds. This checks muxing and duration. Listen separately for timing and inspect rendered pixels.

- Drag a title, then pinch before releasing. Confirm the title returns to its original position and redo remains available. Lock titles and repeat.
- Nudge an overlay by less than 5 dp. It should stay put. Tap near the end of the overlay and check that its controls open.
- Apply **Big pixels**, **Diagonal band** and **Candle pool** to the overlay. Confirm the main clip stays unchanged, then undo, redo and reopen the project.
- Import mixed uppercase PNG, JPEG, WebP and MP4 files. Scroll the media pool while thumbnails load, relink a file and leave the project before the next thumbnail finishes.
- Cancel during encoding and start another export. Verify that late callbacks do not close the new progress dialog.

## 0.33 · Photo and navigation

- Tap a split photo between two videos. Compare **Fit** and **Fill**, rotate once, and undo. Check that the other half and the original media stay unchanged. Set duration to 1.25 seconds, cancel and repeat with Apply. Check the playhead stays inside the same photo and the start trim survives undo, redo and reopening.
- Repeat with V1 locked and with ripple enabled. A locked edit should leave the timeline alone. With ripple enabled, unlocked items after the changed photo should move by the duration difference.
- From Color, enable bypass and return to Photo. Check the grade is visible again and the timeline returns in portrait. Scrub onto a video and confirm that photo duration is unavailable. Try a keyframed still and verify that the zoom shortcut opens keyframes.
- Rotate between phone portrait and landscape with the panel open. Test More with a hardware or onscreen keyboard. Find track locks from Edit, clear the query and verify that the previous category returns.

## 0.34 · Workspaces and local automation

- Check Lite, Balanced and Studio at 320 and 360 dp in portrait, in landscape and on a wide tablet. Switch while an inspector is open. Verify the project and Undo stack stay intact. Restart and check the last workspace. Toggle **Settings → Timeline → Animate menus** and check tab changes.
- In Lite on a portrait phone, verify Auto, Split and Clip share the playback row. Tap the main track to adjust a shot. Browse Templates, then switch to All. In Studio, move from Trim to Keys using the side dock. Rotate back to portrait and check navigation and layer scrolling.
- On a photo of two separated people, tap **Smart mask**. Tap empty background, then the smaller person. Check the selection tint, apply Color pop, invert, change strength and feather, split, reopen and undo. Compare the result in preview and a saved movie. Test a clip with two people crossing and check for swaps.
- Reframe an SDR shot with a moving subject from a playhead in the middle. Check the beginning, end and direction of the generated keys. Cancel a 9:16 change with overlays and existing keys, then accept and undo it. Verify no edits after cancellation, an empty detection or a clip longer than 60 seconds.
- With a hand-graded shot, a photo with camera keys and an untreated still, run Smart finish. Confirm it preserves existing grades and camera keys. Check that the entire change undoes together. Lock V1 and repeat. Add fades twice and confirm prior transitions survive.
