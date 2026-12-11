#!/usr/bin/env bash
# build.sh — Pure Android SDK APK builder for Thermal Doctor (@huyzxr)
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-/opt/antigem/android-sdk}"
BT="${ANDROID_BUILD_TOOLS:-$SDK/build-tools/36.0.0}"
PLATFORM_JAR="${ANDROID_PLATFORM_JAR:-$SDK/platforms/android-36/android.jar}"

SRC_MAIN="$ROOT_DIR/app/src/main"
BUILD_DIR="$ROOT_DIR/build"
GEN_DIR="$BUILD_DIR/gen"
OBJ_DIR="$BUILD_DIR/obj"
DEX_DIR="$BUILD_DIR/dex"
DIST_DIR="$ROOT_DIR/dist"
RES_ZIP="$BUILD_DIR/res.zip"
UNALIGNED="$BUILD_DIR/unaligned.apk"
ALIGNED="$BUILD_DIR/aligned.apk"

VER_NAME="$(grep -oE 'android:versionName="[^"]+"' "$SRC_MAIN/AndroidManifest.xml" | cut -d'"' -f2)"
VER_CODE="$(grep -oE 'android:versionCode="[^"]+"' "$SRC_MAIN/AndroidManifest.xml" | cut -d'"' -f2)"
OUT_APK="$DIST_DIR/ThermalDoctor_v${VER_NAME}_huyzxr.apk"

KEYSTORE="${TD_KEYSTORE:-$ROOT_DIR/keystore/dev.jks}"
KEY_ALIAS="${TD_KEY_ALIAS:-thermaldoctor}"
KEY_PASS="${TD_KEY_PASS:-android123}"

rm -rf "$BUILD_DIR"
mkdir -p "$GEN_DIR" "$OBJ_DIR" "$DEX_DIR" "$DIST_DIR" "$(dirname "$KEYSTORE")"

# Choose aapt2 (supports host native or apktool fallback on ARM64 Linux)
if [ -n "${AAPT2_CMD:-}" ]; then
  read -r -a AAPT2 <<< "$AAPT2_CMD"
elif [ -x "$BT/aapt2" ] && "$BT/aapt2" version >/dev/null 2>&1; then
  AAPT2=("$BT/aapt2")
else
  AAPT2=(aapt2)
fi

"${AAPT2[@]}" compile --dir "$SRC_MAIN/res" -o "$RES_ZIP"
"${AAPT2[@]}" link \
  -I "$PLATFORM_JAR" \
  --manifest "$SRC_MAIN/AndroidManifest.xml" \
  -A "$SRC_MAIN/assets" \
  --java "$GEN_DIR" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  --version-code "$VER_CODE" \
  --version-name "$VER_NAME" \
  -o "$UNALIGNED" \
  "$RES_ZIP"

JAVA_FILES=()
while IFS= read -r -d '' f; do JAVA_FILES+=("$f"); done < <(find "$SRC_MAIN/java" "$GEN_DIR" -name "*.java" -print0)

javac --release 11 -encoding UTF-8 -classpath "$PLATFORM_JAR" -d "$OBJ_DIR" "${JAVA_FILES[@]}"

CLASS_FILES=()
while IFS= read -r -d '' f; do CLASS_FILES+=("$f"); done < <(find "$OBJ_DIR" -name "*.class" -print0)

"$BT/d8" --release --min-api 26 --lib "$PLATFORM_JAR" --output "$DEX_DIR" "${CLASS_FILES[@]}"

(cd "$DEX_DIR" && zip -u -0 "$UNALIGNED" classes.dex)
zipalign -f -p 4 "$UNALIGNED" "$ALIGNED"

if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair \
    -keystore "$KEYSTORE" -storepass "$KEY_PASS" -keypass "$KEY_PASS" \
    -alias "$KEY_ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Thermal Doctor, OU=huyzxr, O=huyzxr, L=VN, C=VN" -noprompt
fi

"$BT/apksigner" sign \
  --ks "$KEYSTORE" --ks-key-alias "$KEY_ALIAS" \
  --ks-pass "pass:$KEY_PASS" --key-pass "pass:$KEY_PASS" \
  --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT_APK" "$ALIGNED"

"$BT/apksigner" verify "$OUT_APK"
echo "Built: $OUT_APK"
sha256sum "$OUT_APK"
