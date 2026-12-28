# Original silent player diagnostics

These original synthetic video clips are generated locally with FFmpeg, not obtained from films, TV, music or another creator. They are intended for unrestricted playback testing of NovelBook. No audio track. Each clip is 12 s; H.264 baseline, yuv420p, sample aspect ratio 1:1, fast-start MP4. The visible yellow border, cyan 100×100 reference square, moving green marker and frame counter help diagnose cropping, stretching and frame pacing.

- `landscape-60.mp4`: 640×360 / 16:9, 60 fps
- `portrait-30.mp4`: 360×640 / 9:16, 30 fps
- `classic-30.mp4`: 480×360 / 4:3, 30 fps
- `square-30.mp4`: 360×360 / 1:1, 30 fps
- `hls/index.m3u8`: 640×360 / 60 fps, 3 same-origin MPEG-TS VOD segments of 4 s

`create.py` is the clip generator (FFmpeg and DejaVu Sans required). No data or app source changes; clips are short tests, not a bandwidth or production-quality movie benchmark.
