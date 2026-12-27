#!/usr/bin/env bash
# Builds Zayn without Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner.
# Needs a JDK 11+ and an Android SDK with build-tools 33.0.2 and platform 33.
set -euo pipefail
: "${ANDROID_HOME:?set ANDROID_HOME to your SDK root}"
BT="$ANDROID_HOME/build-tools/33.0.2"
AJ="$ANDROID_HOME/platforms/android-33/android.jar"
OUT=build
rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/base.apk" -I "$AJ" --manifest AndroidManifest.xml \
  --min-sdk-version 24 --target-sdk-version 33 --version-code 1 --version-name 1.0 "$OUT/res.zip"

javac -source 8 -target 8 -bootclasspath "$AJ" -d "$OUT/classes" $(find src -name '*.java')
"$BT/d8" --lib "$AJ" --min-api 24 --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')

cp "$OUT/base.apk" "$OUT/app.apk"
(cd "$OUT/dex" && zip -q -u ../app.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/app.apk" "$OUT/aligned.apk"

if [ ! -f zayn-release.keystore ]; then
  keytool -genkeypair -keystore zayn-release.keystore -storepass zaynpass -keypass zaynpass \
    -alias zayn -keyalg RSA -keysize 2048 -validity 10950 \
    -dname "CN=Jason Sami, OU=Zayn, O=Zayn, L=Aqaba, ST=Aqaba, C=JO"
fi
"$BT/apksigner" sign --ks zayn-release.keystore --ks-pass pass:zaynpass --key-pass pass:zaynpass \
  --out "$OUT/Zayn-1.0.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify "$OUT/Zayn-1.0.apk"
echo "built $OUT/Zayn-1.0.apk"
