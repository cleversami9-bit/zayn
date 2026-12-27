# Zayn — retouch studio for Android

Zayn is a photo retoucher built around three things: a curated set of looks, honest light and colour
control, and a skin-retouch pass that keeps texture instead of smearing it. One Activity, no
third-party UI libraries, no image-loading library, no analytics. Everything is drawn by hand on a
dark studio surface.

| Presets | Light | Retouch |
| --- | --- | --- |
| ![](screenshots/01-presets.png) | ![](screenshots/03-light.png) | ![](screenshots/04-retouch.png) |

## What it does

- **Eight looks**, each with a live thumbnail rendered from your own photo: Original, Sand, Midnight,
  Bloom, Film, Mono, Dusk, Clean.
- **Light** — exposure, contrast, fade.
- **Color** — saturation, warmth.
- **Retouch** — smooth skin (edge-aware, so eyes, teeth and hair stay sharp), glow, sharpen.
- **Hold the photo** to see the original, release to see the edit.
- **Save** writes a full-resolution JPEG to `Pictures/Zayn` and shows it in the gallery.

## How the pipeline works

Grading runs as a single `ColorMatrix` through a `Canvas`, so it is native-fast and live while you
drag. Retouch runs as one pixel pass over a separable integer box blur: the smoothing weight falls
off with the local difference between the pixel and its blurred version, which is what keeps edges
and hair. Previews render at 1080 px on a worker thread with stale requests dropped; the saved file
renders at up to 2400 px.

Photos come in through the system picker (`ACTION_OPEN_DOCUMENT`), so the app needs no storage
permission on Android 10+. EXIF orientation is applied on load.

## Build

No Gradle needed. You need a JDK 11+ and an Android SDK with `build-tools;33.0.2` and
`platforms;android-33`.

```bash
export ANDROID_HOME=/path/to/android-sdk
./build.sh          # -> build/Zayn-1.0.apk
```

`build.sh` runs `aapt2 compile/link`, `javac`, `d8`, `zipalign`, then signs with a self-signed
release key (created on first run, gitignored).

- package `com.jasonsami.zayn`, version 1.0 (1)
- minSdk 24, targetSdk 33
- APK size: 42 KB

## What has been verified

- The APK is signed and structurally valid: `apksigner verify` passes, the manifest declares the
  launcher activity, and `classes.dex` (33 classes) sits at the archive root.
- The editor UI and the image pipeline were executed and rendered headlessly against the Android
  framework (API 33, native graphics) in `harness/RenderHarness.java`, which builds the real
  `EditorScreen`, dispatches real touch events to the sliders and writes the screenshots in this
  README. Values the harness reports after dragging: exposure +32, contrast +16, smooth 72, glow 40,
  sharpen 30 — and the pixels above are what came out.
- Not verified: installation on a physical handset, and the `MediaStore` save on a device. There is
  no Android device and no KVM on the machine this was built on, so those two steps are the gap.

## Layout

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
```
