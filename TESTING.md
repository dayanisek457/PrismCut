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
