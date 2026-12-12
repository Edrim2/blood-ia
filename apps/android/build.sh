#!/usr/bin/env bash
# Builds the blood-ia Android APK without Gradle, using only the Android SDK
# command line tools (aapt2, javac, d8, zipalign, apksigner).
set -euo pipefail

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
BT="${BUILD_TOOLS_DIR:-$SDK/build-tools/34.0.0}"
ANDROID_JAR="$SDK/platforms/android-34/android.jar"
AAPT2="$BT/aapt2"
ZIPALIGN="$BT/zipalign"
APKSIGNER="$BT/apksigner"

# Android on ARM (e.g. this proot environment): the SDK tools are x86_64
# binaries, so fall back to the qemu wrapper when they cannot run natively.
if ! "$AAPT2" version >/dev/null 2>&1; then
  if [ -x "$SDK/aapt2-arm64" ] && command -v qemu-x86_64 >/dev/null 2>&1; then
    AAPT2="$SDK/aapt2-arm64"
    ZIPALIGN="qemu-x86_64 -L /usr/x86_64-linux-gnu $BT/zipalign"
  else
    echo "error: cannot run aapt2 ($BT/aapt2) on this machine" >&2
    exit 1
  fi
fi

cd "$(dirname "$0")"

OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex"

echo "==> compiling resources"
"$AAPT2" compile --dir res -o "$OUT/res.zip"

echo "==> linking APK"
"$AAPT2" link \
  -o "$OUT/app-unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --min-sdk-version 24 \
  --target-sdk-version 34 \
  "$OUT/res.zip"

echo "==> compiling java"
javac -source 11 -target 11 -encoding UTF-8 -classpath "$ANDROID_JAR" \
  -d "$OUT/classes" \
  src/ai/blood/bloodia/MainActivity.java

echo "==> dexing"
"$BT/d8" --release --min-api 24 --lib "$ANDROID_JAR" \
  --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

cp "$OUT/dex/classes.dex" "$OUT/classes.dex"
(cd "$OUT" && zip -q -j app-unsigned.apk classes.dex)

echo "==> aligning"
$ZIPALIGN -f 4 "$OUT/app-unsigned.apk" "$OUT/app-aligned.apk"

echo "==> signing"
if [ ! -f "$OUT/blood-ia.keystore" ]; then
  keytool -genkeypair \
    -keystore "$OUT/blood-ia.keystore" \
    -alias bloodia \
    -storepass bloodia \
    -keypass bloodia \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=blood-ia, O=blood-ia, C=BR" >/dev/null 2>&1
fi

"$APKSIGNER" sign \
  --ks "$OUT/blood-ia.keystore" \
  --ks-pass pass:bloodia \
  --key-pass pass:bloodia \
  --out "$OUT/blood-ia.apk" \
  "$OUT/app-aligned.apk"

echo "==> verifying"
"$APKSIGNER" verify --print-certs "$OUT/blood-ia.apk" | head -5
"$AAPT2" dump badging "$OUT/blood-ia.apk" | grep -E "^package|sdkVersion|application-label"

cp "$OUT/blood-ia.apk" ../../blood-ia.apk
echo
echo "APK pronto: $(pwd)/$OUT/blood-ia.apk"
echo "Cópia em:    $(cd ../.. && pwd)/blood-ia.apk"
