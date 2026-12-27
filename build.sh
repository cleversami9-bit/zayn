#!/usr/bin/env bash
# Builds Zayn 1.2 without Gradle: fetch deps -> aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Needs a JDK 11+ and an Android SDK with build-tools 33.0.2 and platform 33.
#
# The face mesh and the person segmentation are real on-device models:
#   com.google.mediapipe:tasks-vision:0.10.14  (classes + native libs)
#   com.google.mediapipe:tasks-core:0.10.14
#   face_landmarker.task    478-point face mesh
#   selfie_segmenter.tflite person vs background
# They are downloaded on first build and are not committed to the repo.
set -euo pipefail

: "${ANDROID_HOME:?set ANDROID_HOME to your SDK root}"
BT="$ANDROID_HOME/build-tools/33.0.2"
AJ="$ANDROID_HOME/platforms/android-33/android.jar"
OUT=build
DEPS=deps
MPV=0.10.14

mkdir -p "$DEPS/jars" "$DEPS/assets" "$DEPS/lib/arm64-v8a" "$DEPS/lib/armeabi-v7a"

fetch() { [ -f "$2" ] || curl -sSL -o "$2" "$1"; }

fetch "https://dl.google.com/dl/android/maven2/com/google/mediapipe/tasks-vision/$MPV/tasks-vision-$MPV.aar" \
      "$DEPS/tasks-vision.aar"
fetch "https://dl.google.com/dl/android/maven2/com/google/mediapipe/tasks-core/$MPV/tasks-core-$MPV.aar" \
      "$DEPS/tasks-core.aar"
fetch "https://storage.googleapis.com/mediapipe-models/face_landmarker/face_landmarker/float16/1/face_landmarker.task" \
      "$DEPS/assets/face_landmarker.task"
fetch "https://storage.googleapis.com/mediapipe-models/image_segmenter/selfie_segmenter/float16/latest/selfie_segmenter.tflite" \
      "$DEPS/assets/selfie_segmenter.tflite"

if [ ! -f "$DEPS/jars/tasks-vision.jar" ]; then
  (cd "$DEPS" && unzip -o -q tasks-vision.aar classes.jar "jni/*" -d x && \
   mv x/classes.jar jars/tasks-vision.jar && \
   cp x/jni/arm64-v8a/libmediapipe_tasks_vision_jni.so lib/arm64-v8a/ && \
   cp x/jni/armeabi-v7a/libmediapipe_tasks_vision_jni.so lib/armeabi-v7a/ && rm -rf x)
fi
if [ ! -f "$DEPS/jars/tasks-core.jar" ]; then
  (cd "$DEPS" && unzip -o -q tasks-core.aar classes.jar -d y && mv y/classes.jar jars/tasks-core.jar && rm -rf y)
fi

MP="$DEPS/jars/tasks-vision.jar:$DEPS/jars/tasks-core.jar"

rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/pack/lib/arm64-v8a" \
  "$OUT/pack/lib/armeabi-v7a" "$OUT/pack/assets"

"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest AndroidManifest.xml \
  --min-sdk-version 24 --target-sdk-version 33 --version-code 3 --version-name 1.2 "$OUT/res.zip"

javac -source 8 -target 8 -bootclasspath "$AJ" -cp "$MP" -d "$OUT/classes" $(find src -name '*.java')
JAVA_OPTS="-Xmx700m" "$BT/d8" --lib "$AJ" --min-api 24 --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class') "$DEPS/jars/tasks-vision.jar" "$DEPS/jars/tasks-core.jar"

cp "$OUT/base.apk" "$OUT/app.apk"
cp "$OUT"/dex/classes*.dex "$OUT/pack/"
cp "$DEPS"/lib/arm64-v8a/*.so "$OUT/pack/lib/arm64-v8a/"
cp "$DEPS"/lib/armeabi-v7a/*.so "$OUT/pack/lib/armeabi-v7a/"
cp "$DEPS"/assets/face_landmarker.task "$OUT/pack/assets/"
cp "$DEPS"/assets/selfie_segmenter.tflite "$OUT/pack/assets/"
(cd "$OUT/pack" && zip -q -r ../app.apk classes.dex assets lib)

"$BT/zipalign" -f -p 4 "$OUT/app.apk" "$OUT/aligned.apk"

if [ ! -f zayn-release.keystore ]; then
  keytool -genkeypair -keystore zayn-release.keystore -storepass zaynpass -keypass zaynpass \
    -alias zayn -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=Jason Sami, OU=Zayn, O=Zayn, L=Aqaba, ST=Aqaba, C=JO"
fi
"$BT/apksigner" sign --ks zayn-release.keystore --ks-pass pass:zaynpass --key-pass pass:zaynpass \
  --out "$OUT/Zayn-1.2.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify "$OUT/Zayn-1.2.apk"
echo "built $OUT/Zayn-1.2.apk"
