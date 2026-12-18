#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DESKTOP_DIR="$(dirname "$SCRIPT_DIR")"
ROOT_DIR="$(dirname "$DESKTOP_DIR")"

cd "$ROOT_DIR"
if [ -x "./gradlew" ]; then
  ./gradlew -p desktop installDist
elif command -v gradle >/dev/null 2>&1; then
  gradle -p desktop installDist
else
  echo "ERROR: Neither ./gradlew nor gradle command was found." >&2
  exit 1
fi

INSTALL_ROOT="$DESKTOP_DIR/build/install"
DIST_LIB="$(find "$INSTALL_ROOT" -mindepth 2 -maxdepth 2 -type d -name lib | head -n 1 || true)"
if [ -z "$DIST_LIB" ] || [ ! -d "$DIST_LIB" ]; then
  echo "ERROR: Installed desktop lib directory not found under $INSTALL_ROOT" >&2
  exit 1
fi

MAIN_JAR_PATH="$(find "$DIST_LIB" -maxdepth 1 -type f -name 'NosferatoDesktop*.jar' | head -n 1 || true)"
if [ -z "$MAIN_JAR_PATH" ]; then
  MAIN_JAR_PATH="$(find "$DIST_LIB" -maxdepth 1 -type f -name '*.jar' | head -n 1 || true)"
fi
if [ -z "$MAIN_JAR_PATH" ] || [ ! -f "$MAIN_JAR_PATH" ]; then
  echo "ERROR: Main JAR not found in $DIST_LIB" >&2
  ls -la "$DIST_LIB" >&2 || true
  exit 1
fi
MAIN_JAR="$(basename "$MAIN_JAR_PATH")"

if ! command -v jpackage >/dev/null 2>&1; then
  echo "ERROR: jpackage tool not found in PATH." >&2
  exit 1
fi

OUT_DIR="$DESKTOP_DIR/build/dist-linux"
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

JLINK_OPTS=(--strip-native-commands --no-header-files --no-man-pages)
if command -v objcopy >/dev/null 2>&1; then
  JLINK_OPTS+=(--strip-debug)
fi

echo "Packaging Linux app from $DIST_LIB (main JAR: $MAIN_JAR)..."
jpackage \
  --type app-image \
  --name "NosferatoLastDelivery" \
  --app-version "2.0.0" \
  --input "$DIST_LIB" \
  --main-jar "$MAIN_JAR" \
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
  --jlink-options "${JLINK_OPTS[*]}" \
  --dest "$OUT_DIR"

if [ ! -d "$OUT_DIR/NosferatoLastDelivery" ]; then
  echo "ERROR: jpackage app-image output missing in $OUT_DIR" >&2
  exit 1
fi

TAR_OUT="$OUT_DIR/Nosferato-Last-Delivery-Linux-x64.tar.gz"
tar -czf "$TAR_OUT" -C "$OUT_DIR" "NosferatoLastDelivery"
if [ ! -s "$TAR_OUT" ]; then
  echo "ERROR: Failed to create non-empty Linux archive $TAR_OUT" >&2
  exit 1
fi

if command -v dpkg-deb >/dev/null 2>&1 && command -v fakeroot >/dev/null 2>&1; then
  jpackage \
    --type deb \
    --name "nosferato-last-delivery" \
    --app-version "2.0.0" \
    --vendor "Nosferato Studio" \
    --input "$DIST_LIB" \
    --main-jar "$MAIN_JAR" \
    --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
    --jlink-options "${JLINK_OPTS[*]}" \
    --linux-shortcut \
    --dest "$OUT_DIR"
fi

ls -lh "$OUT_DIR"
echo "Linux export ready in $OUT_DIR"
