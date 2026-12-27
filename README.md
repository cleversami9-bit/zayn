# Zayn — retouch studio for Android

Zayn is a photo retoucher with a real face mesh and real person segmentation running on the device.
Fourteen looks, honest light and colour control, face and body shaping driven by 478 landmarks, skin
and makeup work on the mesh's own contours, and a background pass driven by a segmentation mask.
One Activity, no third-party UI libraries, no image-loading library, no analytics. Every control is
drawn by hand on a dark studio surface.

| Face | Body | Crop |
| --- | --- | --- |
| ![](screenshots/shot-face.png) | ![](screenshots/shot-body.png) | ![](screenshots/shot-crop.png) |

## What it does

- **14 presets**, each with a live thumbnail rendered from your own photo: Original, Sand, Midnight,
  Bloom, Film, Mono, Dusk, Clean, Peach, Sage, Steel, Sunset, Noir, Amber.
- **Light** — exposure, contrast, fade. **Colour** — saturation, warmth.
- **Face**, anchored on the 478-point mesh: iris colour (6 lenses plus off, pupil and highlight
  preserved), lip colour (5 plus off), face slim, eyes bigger, nose width, chin, forehead, smooth
  skin, teeth white, eye bright, blush, eye shadow.
- **Body**: waist and longer legs, both read off the person mask — the narrowest row in the torso is
  taken as the waist — plus portrait blur, cut-out with a white, black or grey fill, and a heal brush
  and a liquify brush for whatever the models miss.
- **Crop**: draggable frame with thirds grid, Free / 1:1 / 4:5 / 16:9 / 9:16, rotate 90, flip, reset.
- Undo and redo across every change, share to the system sheet, save to `Pictures/Zayn`, hold the
  photo to compare with the original.

## The models

Bundled as assets and run on the device through MediaPipe Tasks:

- `face_landmarker.task` (3.6 MB) — 478-point face mesh, used for every face-aware effect.
- `selfie_segmenter.tflite` (244 KB) — person versus background, used for the background blur, the
  cut-out and the body shaping.

`build.sh` downloads `com.google.mediapipe:tasks-vision` and `tasks-core` (0.10.14) plus both models
on first run; none of that is committed.

## How the pipeline works

Warp and beauty run first, in the photo's own coordinates, so the mesh lines up: an inverse-mapped
set of elliptical scale fields for shaping, then one pixel pass for the skin, makeup and background
work. Then geometry (rotate, flip, crop), then a `ColorMatrix` grade, then the retouch pass
(separable box blur, edge-aware smoothing, glow, unsharp mask). Previews render at 1080 px on a worker
thread with stale requests dropped; exports render at up to 2400 px.

Photos come in through the system picker, so no storage permission is needed on Android 10+.

## Build

No Gradle. A JDK 11+ and an Android SDK with `build-tools;33.0.2` and `platforms;android-33`:

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh          # -> build/Zayn-1.2.apk
```

- package `com.jasonsami.zayn`, version 1.2 (3)
- minSdk 24, targetSdk 33
- 13 MB, arm64-v8a and armeabi-v7a (no x86_64, so not an emulator build)

## What has been verified, and what has not

Verified:

- The APK is signed and structurally valid: `apksigner verify` passes, the launcher activity is
  declared, `classes.dex` carries MediaPipe's `FaceLandmarker` and `ImageSegmenter`, and
  `lib/` and `assets/` hold the native libraries and both models.
- Every effect was executed and rendered: the same two models were run on the test photos, their
  real landmark and mask output was pushed through this app's own Java code in the harness, and the
  resulting pixels were inspected one effect at a time — teeth, lips, blush, eye shadow, face slim,
  eyes bigger, iris, heal, portrait blur, cut-out and the body shaping all visibly change the image.

Not verified:

- The Java call into MediaPipe's native inference has never run on a device or emulator; there was
  no Android hardware and no KVM on the machine this was built on.
- Installation on a handset, and the `MediaStore` save.
- Iris colour is subtle on squinting or heavily lined eyes; it lands on the iris when the eye is open.

## Layout

```
src/com/jasonsami/zayn/
  MainActivity.java     activity, picker, worker threads, mesh and mask detection, save and share
  EditorScreen.java     the whole UI, built in code
  ImageEngine.java      pipeline: warp, beauty, geometry, grade, retouch
  Mesh.java             MediaPipe FaceLandmarker wrapper, 478 landmarks
  Segment.java          MediaPipe ImageSegmenter wrapper, person mask
  Shapes.java           landmark and silhouette to warp operations
  FaceFx.java           teeth, eyes, iris, lips, blush, shadow, heal, background
  Warp.java             inverse-mapped local scale and drag fields
  CropView.java         draggable crop frame
  PhotoView.java        the preview canvas
  SliderView.java       hand-drawn slider
  PresetStrip.java      live thumbnails
  TabRow.java           tool tabs
  SaveUtil.java         MediaStore write
  Params.java, Preset.java, Theme.java, Ui.java
res/                    launcher icon, theme, strings
harness/                headless render harness used for the screenshots
```

## Releases

`release/Zayn-1.2.apk` is the current build (13 MB, versionCode 3, signed with the project key); it is
also attached to [releases](https://github.com/cleversami9-bit/zayn/releases). `release/Zayn-1.0.apk`
is kept as the first published build.
