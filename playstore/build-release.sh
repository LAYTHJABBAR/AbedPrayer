#!/usr/bin/env bash
# Release build for Google Play: AAB (bundletool) + release-signed APK.
# Manual toolchain, no Gradle. targetSdk 36 (Play requirement since 31 Aug 2026).
set -euo pipefail

APP_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PS_DIR="$APP_DIR/playstore"
BUILD_ROOT="$HOME/workspace/android-build"
export JAVA_HOME="$BUILD_ROOT/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
export JAVA_TOOL_OPTIONS="-Xmx1024m"

SDK="$BUILD_ROOT/sdk"
BT="$SDK/build-tools/36.0.0"
ANDROID_JAR="$SDK/platforms/android-36/android.jar"
BUNDLETOOL="$BUILD_ROOT/dl/bundletool-all-1.18.3.jar"
WORK="$PS_DIR/build"
KEYSTORE="$PS_DIR/release.keystore"
KEEP_SAFE="$PS_DIR/KEYSTORE-KEEP-SAFE.txt"
ALIAS="abedprayer-release"
VERSION_CODE=4
VERSION_NAME="1.3"
MIN_SDK=26
TARGET_SDK=36

mkdir -p "$PS_DIR" "$WORK"

# --- release keystore (generated once; password only in KEEP-SAFE file) ---
if [ ! -f "$KEYSTORE" ]; then
    echo "== generating release keystore =="
    PW="$(openssl rand -base64 32 | tr -d '/+=' | head -c 32)"
    keytool -genkeypair -keystore "$KEYSTORE" -storetype PKCS12 \
        -storepass "$PW" -keypass "$PW" -alias "$ALIAS" \
        -keyalg RSA -keysize 4096 -validity 10950 \
        -dname "CN=Layth Alshareefi, O=Abed Apps, C=CA" >/dev/null 2>&1
    cat > "$KEEP_SAFE" <<EOF
====================================================================
  RELEASE KEYSTORE - KEEP THIS FILE AND release.keystore SAFE!
====================================================================
App:        الصلاة والقرآن الشيعي (com.layth.abedprayer)
Keystore:   release.keystore (same folder as this file)
Alias:      $ALIAS
Password:   $PW
Key type:   RSA 4096, valid ~30 years

WARNINGS:
- This key signs every Play Store upload. With Play App Signing,
  Google holds the final app-signing key and this is your UPLOAD key;
  if you lose it, you must ask Google Play support to reset it
  (slow, identity checks). If you ever distribute outside Play,
  losing this key means you can NEVER update the app again.
- Back up BOTH files in at least two places (password manager,
  encrypted USB, cloud vault). Never commit them to a public repo,
  never share the password.
- Anyone with this keystore + password can sign apps as you.
====================================================================
EOF
    chmod 600 "$KEYSTORE" "$KEEP_SAFE"
    unset PW
fi
PW="$(grep '^Password:' "$KEEP_SAFE" | awk '{print $2}')"

rm -rf "$WORK"
mkdir -p "$WORK/classes" "$WORK/dex" "$WORK/gen" "$WORK/module/base"

echo "== aapt2 compile =="
"$BT/aapt2" compile --dir "$APP_DIR/res" -o "$WORK/res.zip"

echo "== aapt2 link (proto, for AAB) =="
"$BT/aapt2" link --proto-format -o "$WORK/linked-proto.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$APP_DIR/AndroidManifest.xml" \
    --min-sdk-version $MIN_SDK \
    --target-sdk-version $TARGET_SDK \
    --version-code $VERSION_CODE \
    --version-name "$VERSION_NAME" \
    --java "$WORK/gen" \
    -A "$APP_DIR/assets" \
    "$WORK/res.zip"

echo "== javac (against android-36) =="
find "$APP_DIR/src" "$WORK/gen" -name "*.java" > "$WORK/sources.txt"
javac -source 8 -target 8 -encoding UTF-8 \
    -classpath "$ANDROID_JAR" \
    -d "$WORK/classes" \
    @"$WORK/sources.txt"

echo "== d8 =="
find "$WORK/classes" -name "*.class" > "$WORK/classes.txt"
"$BT/d8" --lib "$ANDROID_JAR" --min-api $MIN_SDK \
    --output "$WORK/dex" \
    @"$WORK/classes.txt"

echo "== assemble base module =="
(cd "$WORK" && unzip -q -o linked-proto.apk -d linked)
mkdir -p "$WORK/module/base/manifest" "$WORK/module/base/dex"
cp "$WORK/linked/AndroidManifest.xml" "$WORK/module/base/manifest/AndroidManifest.xml"
cp "$WORK/linked/resources.pb" "$WORK/module/base/resources.pb"
cp -r "$WORK/linked/res" "$WORK/module/base/res"
cp -r "$WORK/linked/assets" "$WORK/module/base/assets"
cp "$WORK/dex/classes.dex" "$WORK/module/base/dex/classes.dex"
echo "native libs in module:"; find "$WORK/module" -name "*.so" | wc -l
(cd "$WORK/module/base" && zip -qr "$WORK/base.zip" .)

echo "== bundletool build-bundle =="
java -jar "$BUNDLETOOL" build-bundle \
    --modules="$WORK/base.zip" \
    --output="$WORK/unsigned.aab" --overwrite

echo "== sign AAB (jarsigner) =="
cp "$WORK/unsigned.aab" "$PS_DIR/AbedPrayer-release.aab"
jarsigner -keystore "$KEYSTORE" -storepass "$PW" -keypass "$PW" \
    -sigalg SHA256withRSA -digestalg SHA-256 \
    "$PS_DIR/AbedPrayer-release.aab" "$ALIAS" >/dev/null

echo "== validate AAB =="
java -jar "$BUNDLETOOL" validate --bundle="$PS_DIR/AbedPrayer-release.aab"
jarsigner -verify "$PS_DIR/AbedPrayer-release.aab" | head -3
java -jar "$BUNDLETOOL" get-size total --apks="$WORK/app.apks" 2>/dev/null || true
java -jar "$BUNDLETOOL" build-apks --bundle="$PS_DIR/AbedPrayer-release.aab" \
    --output="$WORK/app.apks" --overwrite >/dev/null
echo "estimated download size (bytes):"
java -jar "$BUNDLETOOL" get-size total --apks="$WORK/app.apks"

echo "== release-signed APK (own testing; signature differs from debug build) =="
"$BT/aapt2" link -o "$WORK/unsigned.apk" \
    -I "$ANDROID_JAR" \
    --manifest "$APP_DIR/AndroidManifest.xml" \
    --min-sdk-version $MIN_SDK \
    --target-sdk-version $TARGET_SDK \
    --version-code $VERSION_CODE \
    --version-name "$VERSION_NAME" \
    -A "$APP_DIR/assets" \
    "$WORK/res.zip"
cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
(cd "$WORK/dex" && zip -q "$WORK/with-dex.apk" classes.dex)
"$BT/zipalign" -f 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$PW" \
    --key-pass "pass:$PW" --ks-key-alias "$ALIAS" \
    --out "$PS_DIR/AbedPrayer-release.apk" "$WORK/aligned.apk"
"$BT/apksigner" verify --verbose "$PS_DIR/AbedPrayer-release.apk" | head -5
"$BT/aapt2" dump badging "$PS_DIR/AbedPrayer-release.apk" > "$WORK/badging.txt"
head -6 "$WORK/badging.txt"
grep -E "^uses-permission" "$WORK/badging.txt" || true
unset PW
ls -la "$PS_DIR/AbedPrayer-release.aab" "$PS_DIR/AbedPrayer-release.apk"
echo "RELEASE BUILD OK"
