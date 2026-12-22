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
