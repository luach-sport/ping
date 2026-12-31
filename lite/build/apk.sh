#!/usr/bin/env bash
# Builds and signs פינג לייט without Gradle (its tools of today no longer build for Android 4.4 in a simple way).
# Needs ANDROID_HOME with build-tools and platforms;android-19, and: PING_KEY, LITE_VERSION, LITE_CODE.
# PING_TRIAL=1: a trial version. bash lite/build/apk.sh result.apk
set -euo pipefail
LITE="$(cd "$(dirname "$0")/.." && pwd)"
ROOT="$LITE/.."
APK="$(realpath -m "${1:?where to put the apk}")"
: "${LITE_VERSION:?}" "${LITE_CODE:?}" "${ANDROID_HOME:?}"
BT="$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)"
SDK="$ANDROID_HOME/platforms/android-19/android.jar"
W="$(mktemp -d)"

echo "1) the screens"
(cd "$LITE" && node build/web.mjs)
mkdir -p "$W/assets" && cp -R "$LITE/out/www" "$W/assets/www"
[ ! -e "$W/assets/www/js" ] || { echo "leftovers in the screens"; exit 1; }

echo "2) names and icons"
mkdir -p "$W/res" "$W/gen"
cp -R "$LITE/apk/res/." "$W/res/"
for d in "$ROOT"/android-res/drawable-*/; do mkdir -p "$W/res/$(basename "$d")"; cp "$d/ic_stat_ping.png" "$W/res/$(basename "$d")/"; done
"$BT/aapt2" compile --dir "$W/res" -o "$W/res.zip"
"$BT/aapt2" link -o "$W/base.apk" -I "$SDK" --manifest "$LITE/apk/AndroidManifest.xml" --custom-package com.luachsport.ping --java "$W/gen" \
  --min-sdk-version 19 --target-sdk-version 22 --version-code "$LITE_CODE" --version-name "$LITE_VERSION" -A "$W/assets" "$W/res.zip"

echo "3) the Java code, against Android 4.4 itself: anything newer stops here"
node "$LITE/build/adapt.mjs" "$W/java"
mkdir -p "$W/classes" "$W/dex"
javac -encoding UTF-8 -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$SDK:$BT/core-lambda-stubs.jar" -d "$W/classes" \
  $(find "$LITE/java/shim" "$W/java" "$W/gen" -name '*.java')
"$BT/d8" --release --min-api 19 --lib "$SDK" --output "$W/dex" $(find "$W/classes" -name '*.class')
(cd "$W/dex" && zip -q "$W/base.apk" classes*.dex)

echo "4) signing (with the old way of signing, the only one 4.4 knows)"
"$BT/zipalign" -f 4 "$W/base.apk" "$W/aligned.apk"
"$BT/apksigner" sign --ks "$ROOT/signing/ping.jks" --ks-key-alias ping --ks-pass env:PING_KEY --key-pass env:PING_KEY \
  --min-sdk-version 19 --v1-signing-enabled true --v2-signing-enabled true --out "$APK" "$W/aligned.apk"
"$BT/apksigner" verify --min-sdk-version 19 --verbose "$APK" | head -5
"$BT/aapt" dump badging "$APK" | grep -E "^(package|sdkVersion|targetSdk|application-label:|launchable)"
ls -l "$APK"
