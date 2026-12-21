#!/usr/bin/env bash
#
# Builds the release APK (R8-minified, resource-shrunk) and leaves a copy at
# ./app_release.apk, signed with the local debug keystore so it installs for testing.
#
#   ./build_release.sh                # build
#   ./build_release.sh --offline      # any extra argument goes straight to Gradle
#
# Four machine-specific things this handles, because each one fails with a message
# that points somewhere else:
#
#   * A JDK. Gradle 9 refuses to start on Java 8, and this machine's default `java`
#     is 8, so the error reads "Gradle requires JVM 17 or later to run" while nothing
#     about the project is wrong. The first JDK found that is 17 or newer is used;
#     an existing JAVA_HOME wins if it qualifies.
#   * The Android SDK. ANDROID_HOME/ANDROID_SDK_ROOT are found and written to
#     local.properties so Gradle does not look in the wrong place.
#   * Signing. `assembleRelease` emits an *unsigned* APK. This signs it with
#     ~/.android/debug.keystore (the standard android / androiddebugkey pair) so
#     `adb install` works. A Play Store upload needs a real keystore instead.
#   * Where the APK landed. The module and file name are stable, so the copy gets
#     one name in one place instead of being hunted for under build/outputs.

set -euo pipefail

cd "$(dirname "$0")"

DEST=app_release.apk
MODULE=${MODULE:-app}
KEYSTORE=${KEYSTORE:-$HOME/.android/debug.keystore}

java_major() {
  "$1" -version 2>&1 | awk -F'"' '/version/ { print $2; exit }' |
    awk -F. '{ print ($1 == 1 ? $2 : $1) }'
}

pick_java_home() {
  if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ] &&
    [ "$(java_major "$JAVA_HOME/bin/java")" -ge 17 ] 2>/dev/null; then
    printf '%s\n' "$JAVA_HOME"
    return 0
  fi

  for candidate in \
    "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
    /usr/local/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
    /usr/local/opt/openjdk \
    /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
    /opt/homebrew/opt/openjdk \
    "$HOME"/Library/Java/JavaVirtualMachines/*/Contents/Home; do
    [ -x "$candidate/bin/java" ] || continue
    if [ "$(java_major "$candidate/bin/java")" -ge 17 ] 2>/dev/null; then
      printf '%s\n' "$candidate"
      return 0
    fi
  done

  return 1
}

pick_android_sdk() {
  for candidate in \
    "${ANDROID_HOME:-}" \
    "${ANDROID_SDK_ROOT:-}" \
    "$HOME/Library/Android/sdk" \
    /usr/local/share/android-sdk \
    /opt/homebrew/share/android-commandlinetools; do
    [ -n "$candidate" ] || continue
    if [ -d "$candidate/platforms" ] && [ -d "$candidate/build-tools" ]; then
      printf '%s\n' "$candidate"
      return 0
    fi
  done

  return 1
}

pick_apksigner() {
  for candidate in \
    "$(ls -d "$ANDROID_HOME"/build-tools/*/apksigner 2>/dev/null | sort | tail -1)" \
    "$(ls -d "$HOME"/Library/Android/sdk/build-tools/*/apksigner 2>/dev/null | sort | tail -1)"; do
    [ -n "$candidate" ] && [ -x "$candidate" ] || continue
    printf '%s\n' "$candidate"
    return 0
  done

  command -v apksigner 2>/dev/null || true
}

if JDK=$(pick_java_home); then
  export JAVA_HOME="$JDK"
  echo "JDK: $JAVA_HOME (Java $(java_major "$JAVA_HOME/bin/java"))"
else
  echo "No JDK 17 or newer found; using the java on PATH (Gradle will refuse it)." >&2
fi

if SDK=$(pick_android_sdk); then
  export ANDROID_HOME="$SDK"
  export ANDROID_SDK_ROOT="$SDK"
  echo "Android SDK: $ANDROID_HOME"
else
  echo "No Android SDK found; set ANDROID_HOME or install the SDK with platforms/build-tools." >&2
  exit 1
fi

if ! grep -q '^sdk\.dir=' local.properties 2>/dev/null; then
  printf 'sdk.dir=%s\n' "$ANDROID_HOME" >> local.properties
fi

echo "Building assembleRelease…"
./gradlew assembleRelease "$@"

APK=""
for f in "$MODULE"/build/outputs/apk/release/*.apk; do
  if [ -f "$f" ]; then
    APK=$f
    break
  fi
done

# A project whose application module is not called `app` still gets a usable result.
if [ -z "$APK" ]; then
  for f in */build/outputs/apk/release/*.apk; do
    if [ -f "$f" ]; then
      APK=$f
      break
    fi
  done
fi

if [ -z "$APK" ]; then
  echo "Build finished but no release APK was found under $MODULE/build/outputs/apk/release/." >&2
  exit 1
fi

cp -f "$APK" "$DEST"

APKSIGNER=$(pick_apksigner)
if [ -z "$APKSIGNER" ]; then
  echo "warning: apksigner not found; the APK is unsigned and will not install." >&2
elif ! "$APKSIGNER" verify "$DEST" >/dev/null 2>&1; then
  if [ -f "$KEYSTORE" ]; then
    echo "Signing with ${KEYSTORE}…"
    "$APKSIGNER" sign \
      --ks "$KEYSTORE" \
      --ks-pass pass:android \
      --key-pass pass:android \
      --ks-key-alias androiddebugkey \
      "$DEST"
  else
    echo "warning: no keystore at $KEYSTORE; the APK is unsigned and will not install." >&2
  fi
fi

printf '\nAPK:     %s (%s)\n' "$PWD/$DEST" "$(du -h "$DEST" | cut -f1)"
printf 'Install: adb install -r %s\n' "$PWD/$DEST"
