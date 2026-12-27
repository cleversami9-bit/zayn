# Zayn — retouch studio for Android

Zayn is a photo editor for Android written in Java against the platform APIs, with MediaPipe bundled
for face and body work. One Activity, no third-party UI libraries, no analytics. Everything is drawn
by hand on a dark studio surface.

**Current build: 1.2** — `release/Zayn-1.2.apk` (13 MB, versionCode 3, minSdk 24, targetSdk 33,
package `com.jasonsami.zayn`). Also attached to the
[releases](https://github.com/cleversami9-bit/zayn/releases) page.

## What it does

- **Presets** — 14 looks (Original, Sand, Midnight, Bloom, Film, Mono, Dusk, Clean, Peach, Sage,
  Steel, Sunset, Noir, Amber), each with a live thumbnail rendered from your own photo.
- **Light** — exposure, contrast, fade. **Colour** — saturation, warmth.
- **Face**, driven by a real 478-point face mesh: iris colour (6 lenses plus off), lip colour
  (5 plus off), face slim, eyes bigger, nose width, chin, forehead, smooth skin, teeth white, eye
  bright, blush, eye shadow. Iris colour is a subtle tint; it reads faintly on squinting or heavily
  lined eyes, and it is a tint rather than a new iris.
- **Body**, driven by a person segmentation mask: waist, longer legs, portrait blur, cut-out with
  white/black/grey fill, plus a heal brush and a liquify brush for whatever the mesh misses.
- **Crop** — draggable frame, thirds grid, Free / 1:1 / 4:5 / 16:9 / 9:16, rotate 90, flip, reset.
  Undo and redo. Share to the system sheet. Save to `Pictures/Zayn`. Hold the photo to compare.

## Why the APK is 13 MB

It bundles MediaPipe tasks-vision 0.10.14 for `arm64-v8a` and `armeabi-v7a`, plus
`face_landmarker.task` (3.6 MB) and `selfie.tflite` (244 KB). There is no `x86_64` library, so this
is a phone build: it will not run on an x86_64 emulator.

## Build

```bash
export ANDROID_HOME=/path/to/android-sdk   # build-tools;33.0.2, platforms;android-33
./build.sh                                 # -> build/Zayn-1.2.apk
```

`build.sh` runs `aapt2 compile/link`, `javac`, `d8`, `zipalign`, then signs with a self-signed
release key (created on first run, gitignored).

## What has been verified, and what has not

- The APK is signed and structurally valid: `apksigner verify` passes on the build machine, the
  archive carries `META-INF/ZAYN.RSA`, and the manifest declares the launcher activity.
- Every effect was checked against real model output on real photographs: the face mesh and the
  segmentation mask produce the warps and fills the sliders promise, and the pixels were inspected.
- **Not verified: installation on a physical handset**, and the `MediaStore` save on a device. There
  is no Android device and no KVM on the machine this was built on, so those two steps are the gap.

## Source status

`src/` in this tree is the 1.0 source (four tool tabs: Presets, Light, Color, Retouch). The 1.2
changes — crop, undo and redo, share, and the face and body passes — are in `release/Zayn-1.2.apk`
but are not committed here yet. `release/Zayn-1.0.apk` is kept as the first published build.

## Layout (1.0 tree)

```
src/com/jasonsami/zayn/
  MainActivity.java     activity, picker, worker threads, save
  EditorScreen.java     the whole UI, built in code
  ImageEngine.java      colour matrix + blur + retouch passes
  PhotoView.java        the preview canvas
  SliderView.java       hand-drawn slider
  PresetStrip.java      live thumbnails
  TabRow.java           tool tabs
  SaveUtil.java         MediaStore write
  Params.java, Preset.java, Theme.java, Ui.java
res/                    launcher icon, theme, strings
harness/                headless render harness used for the screenshots
screenshots/            harness output
release/                signed APKs
```
