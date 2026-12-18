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

OUT_DIR="$DESKTOP_DIR/build/dist-macos"
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

echo "Packaging macOS app from $DIST_LIB (main JAR: $MAIN_JAR)..."
jpackage \
  --type dmg \
  --name "Nosferato Last Delivery" \
  --app-version "2.0.0" \
  --mac-package-identifier "com.aistudio.nosferato.kvrxmp.desktop" \
  --input "$DIST_LIB" \
  --main-jar "$MAIN_JAR" \
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
  --dest "$OUT_DIR"

jpackage \
  --type app-image \
  --name "Nosferato Last Delivery" \
  --app-version "2.0.0" \
  --mac-package-identifier "com.aistudio.nosferato.kvrxmp.desktop" \
  --input "$DIST_LIB" \
  --main-jar "$MAIN_JAR" \
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
  --dest "$OUT_DIR/app"

APP_BUNDLE="$OUT_DIR/app/Nosferato Last Delivery.app"
if [ ! -d "$APP_BUNDLE" ]; then
  echo "ERROR: macOS .app bundle missing: $APP_BUNDLE" >&2
  exit 1
fi

APP_ZIP="$OUT_DIR/Nosferato-Last-Delivery-macOS.app.zip"
ditto -c -k --sequesterRsrc --keepParent "$APP_BUNDLE" "$APP_ZIP"
if [ ! -s "$APP_ZIP" ]; then
  echo "ERROR: Failed to create non-empty macOS zip $APP_ZIP" >&2
  exit 1
fi

ls -lh "$OUT_DIR"
echo "macOS export ready in $OUT_DIR"
