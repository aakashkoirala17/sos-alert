#!/usr/bin/env bash
# Builds SOS Alert without Android Studio, using Ubuntu/Debian packages:
#   sudo apt install openjdk-17-jdk aapt apksigner zipalign dalvik-exchange android-sdk-platform-23
# (Android Studio users can instead open this folder and press Build > Build APK.)
#
# Usage: ./build-apk.sh [output.apk]
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
OUT="${1:-$HERE/SOS-Alert.apk}"
ANDROID_JAR="${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}"
KEYSTORE="${KEYSTORE:-$HERE/sos-release.keystore}"
if [ -z "${KEY_PASS:-}" ]; then
    read -r -s -p "Keystore password: " KEY_PASS; echo
fi
PKG=com.sosalert.app
MAIN="$HERE/app/src/main"

WORK="$(mktemp -d)"
trap 'rm -rf -- "$WORK"' EXIT
mkdir -p "$WORK/flat" "$WORK/gen" "$WORK/classes" "$WORK/dex"

# The Gradle build takes the package name from app/build.gradle, so add it here for aapt2.
sed "s|<manifest |<manifest package=\"$PKG\" |" "$MAIN/AndroidManifest.xml" > "$WORK/AndroidManifest.xml"

echo "1/5 Compiling resources"
aapt2 compile --dir "$MAIN/res" -o "$WORK/flat/res.zip"
aapt2 link -o "$WORK/unsigned.apk" -I "$ANDROID_JAR" \
    --manifest "$WORK/AndroidManifest.xml" --java "$WORK/gen" \
    --min-sdk-version 21 --target-sdk-version 34 \
    --version-code 2 --version-name 1.1 \
    "$WORK/flat/res.zip"

echo "2/5 Compiling Java"
javac -nowarn -source 8 -target 8 -bootclasspath "$ANDROID_JAR" -encoding UTF-8 \
    -d "$WORK/classes" $(find "$MAIN/java" "$WORK/gen" -name '*.java')

echo "3/5 Converting to Android bytecode"
dalvik-exchange --dex --min-sdk-version=21 --output="$WORK/dex/classes.dex" "$WORK/classes"
(cd "$WORK/dex" && zip -q -j "$WORK/unsigned.apk" classes.dex)

echo "4/5 Aligning"
zipalign -f -p 4 "$WORK/unsigned.apk" "$WORK/aligned.apk"

echo "5/5 Signing"
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEY_PASS" -keypass "$KEY_PASS" \
        -alias sos -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=SOS Alert, O=SOS Alert, C=NP" >/dev/null
fi
apksigner sign --v4-signing-enabled false --ks "$KEYSTORE" --ks-pass "pass:$KEY_PASS" --ks-key-alias sos \
    --out "$OUT" "$WORK/aligned.apk"
apksigner verify "$OUT"
echo "Done: $OUT"
