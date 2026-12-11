#!/usr/bin/env bash
# Build HaKiosk without Gradle: javac + d8 + aapt + zipalign + apksigner.
# Requires the Android SDK (platforms/android-36, build-tools/36.0.0) and a JDK.
#
# Usage:
#   ./build.sh           debug build   -> HaKiosk.apk (throwaway debug.keystore)
#   ./build.sh release   release build -> HaKiosk-release.apk, or
#                        HaKiosk-release-unsigned.apk when no signing key is
#                        configured (sign it yourself, see README's Build section)
#
# Release signing resolution:
#   1. RELEASE_KEYSTORE + RELEASE_STORE_PASSWORD env vars
#      (optional RELEASE_KEY_ALIAS, RELEASE_KEY_PASSWORD)
#   2. release.keystore + release.properties in this directory (gitignored)
#   3. neither -> unsigned output
set -euo pipefail
cd "$(dirname "$0")"

MODE="${1:-debug}"
case "$MODE" in
  debug|release) ;;
  *) echo "usage: $0 [debug|release]" >&2; exit 2 ;;
esac

SDK="${ANDROID_HOME:-$HOME/devtools/android-sdk}"
BT="$SDK/build-tools/36.0.0"
JDK="${JAVA_HOME:-$HOME/devtools/jdk}"
export PATH="$JDK/bin:$PATH"
ANDROID_JAR="$SDK/platforms/android-36/android.jar"

mkdir -p build/classes build/dex

echo "==> compiling Java"
javac --release 8 -cp "$ANDROID_JAR" -d build/classes \
    src/com/frameo/hakiosk/MainActivity.java \
    src/com/frameo/hakiosk/SettingsActivity.java \
    src/com/frameo/hakiosk/BootReceiver.java \
    src/com/frameo/hakiosk/MiniServer.java \
    src/com/frameo/hakiosk/NativeCamActivity.java \
    src/com/frameo/hakiosk/UpdateChecker.java \
    src/io/nayuki/qrcodegen/QrCode.java \
    src/io/nayuki/qrcodegen/QrSegment.java \
    src/io/nayuki/qrcodegen/QrSegmentAdvanced.java \
    src/io/nayuki/qrcodegen/BitBuffer.java \
    src/io/nayuki/qrcodegen/DataTooLongException.java

echo "==> dexing"
"$BT/d8" --lib "$ANDROID_JAR" --output build/dex $(find build/classes -name '*.class' | sort)

echo "==> packaging resources and manifest"
"$BT/aapt" package -f -M AndroidManifest.xml -S res -I "$ANDROID_JAR" \
    -F build/HaKiosk-unsigned.apk
(cd build/dex && "$JDK/bin/jar" uf ../HaKiosk-unsigned.apk classes.dex)

echo "==> aligning"
"$BT/zipalign" -f 4 build/HaKiosk-unsigned.apk build/HaKiosk-aligned.apk

if [ "$MODE" = release ]; then
  KS="${RELEASE_KEYSTORE:-}"
  KSP="${RELEASE_STORE_PASSWORD:-}"
  KA="${RELEASE_KEY_ALIAS:-}"
  KP="${RELEASE_KEY_PASSWORD:-}"
  if [ -f release.properties ]; then
    set -a
    # shellcheck disable=SC1091
    . ./release.properties
    set +a
    KS="${RELEASE_KEYSTORE:-$KS}"
    KSP="${RELEASE_STORE_PASSWORD:-$KSP}"
    KA="${RELEASE_KEY_ALIAS:-$KA}"
    KP="${RELEASE_KEY_PASSWORD:-$KP}"
  fi
  [ -z "$KS" ] && [ -f release.keystore ] && KS="release.keystore"

  if [ -n "$KS" ]; then
    if [ -z "$KSP" ]; then
      echo "error: release keystore '$KS' configured but no password" >&2
      echo "       set RELEASE_STORE_PASSWORD or release.properties" >&2
      exit 1
    fi
    SIGN_EXTRA=()
    [ -n "$KA" ] && SIGN_EXTRA+=(--ks-key-alias "$KA")
    [ -n "$KP" ] && SIGN_EXTRA+=(--key-pass "pass:$KP")
    echo "==> signing release APK with $KS"
    "$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KSP" "${SIGN_EXTRA[@]}" \
        --out HaKiosk-release.apk build/HaKiosk-aligned.apk
    OUT="HaKiosk-release.apk"
  else
    OUT="HaKiosk-release-unsigned.apk"
    echo "==> no release key configured: writing UNSIGNED $OUT"
    echo "    sign it with: apksigner sign --ks <keystore> --out HaKiosk-release.apk $OUT"
    cp build/HaKiosk-aligned.apk "$OUT"
  fi
else
  if [ ! -f debug.keystore ]; then
    "$JDK/bin/keytool" -genkeypair -keystore debug.keystore -alias androiddebugkey \
      -keyalg RSA -keysize 2048 -validity 10000 -storepass android -keypass android \
      -dname "CN=Android Debug,O=Android,C=US"
  fi
  echo "==> signing debug APK"
  "$BT/apksigner" sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
    --out HaKiosk.apk build/HaKiosk-aligned.apk
  OUT="HaKiosk.apk"
fi

if [ "$OUT" = "HaKiosk.apk" ] || [ "$OUT" = "HaKiosk-release.apk" ]; then
  "$BT/apksigner" verify "$OUT"
fi
ls -lh "$OUT"
"$BT/aapt" dump badging "$OUT" | head -8
