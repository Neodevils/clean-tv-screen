#!/bin/bash
# Temiz Ekran — Gradle'sız APK build (aapt2 + javac + d8 + zipalign + apksigner)
set -euo pipefail

SDK="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-23"
AJAR="$PLATFORM/android.jar"
KEYSTORE="${KEYSTORE:-/tmp/tvkey.jks}"
STOREPASS="${STOREPASS:-android}"
KEYPASS="${KEYPASS:-android}"
ALIAS="${ALIAS:-tv}"

P="$(cd "$(dirname "$0")" && pwd)"
OUT="$P/build"
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/res"

echo "== resources =="
"$BT/aapt2" compile --dir "$P/res" -o "$OUT/res/resources.zip"
"$BT/aapt2" link -o "$OUT/base.apk" \
    -I "$AJAR" \
    --manifest "$P/AndroidManifest.xml" \
    -A "$P/assets" \
    "$OUT/res/resources.zip"

echo "== javac =="
JAVAC="${JAVAC:-/opt/homebrew/opt/openjdk@17/bin/javac}"
find "$P/src" -name '*.java' > "$OUT/sources.txt"
"$JAVAC" -source 8 -target 8 -encoding UTF-8 \
    -cp "$AJAR" -d "$OUT/classes" @"$OUT/sources.txt"

echo "== d8 =="
JAR="${JAR:-/opt/homebrew/opt/openjdk@17/bin/jar}"
( cd "$OUT/classes" && "$JAR" cf "$OUT/classes.jar" . )
JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}" "$BT/d8" \
    --lib "$AJAR" --output "$OUT/dex" "$OUT/classes.jar"

echo "== package =="
( cd "$OUT/dex" && zip -q "$OUT/base.apk" classes.dex )

echo "== zipalign + sign =="
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign \
    --ks "$KEYSTORE" --ks-pass "pass:$STOREPASS" --key-pass "pass:$KEYPASS" \
    --ks-key-alias "$ALIAS" \
    --out "$P/temizekran.apk" "$OUT/aligned.apk"
"$BT/apksigner" verify --print-certs "$P/temizekran.apk" | head -3

echo "OK -> $P/temizekran.apk"
