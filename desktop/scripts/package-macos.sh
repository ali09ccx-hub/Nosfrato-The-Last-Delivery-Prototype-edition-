#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DESKTOP_DIR="$(dirname "$SCRIPT_DIR")"
ROOT_DIR="$(dirname "$DESKTOP_DIR")"

cd "$ROOT_DIR"
./gradlew -p desktop installDist

DIST_LIB="$DESKTOP_DIR/build/install/desktop/lib"
OUT_DIR="$DESKTOP_DIR/build/dist-macos"
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

jpackage \
  --type dmg \
  --name "Nosferato Last Delivery" \
  --app-version "2.0.0" \
  --mac-package-identifier "com.aistudio.nosferato.kvrxmp.desktop" \
  --input "$DIST_LIB" \
  --main-jar "desktop-2.0.0.jar" \
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
  --dest "$OUT_DIR"

jpackage \
  --type app-image \
  --name "Nosferato Last Delivery" \
  --app-version "2.0.0" \
  --mac-package-identifier "com.aistudio.nosferato.kvrxmp.desktop" \
  --input "$DIST_LIB" \
  --main-jar "desktop-2.0.0.jar" \
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
  --dest "$OUT_DIR/app"

ditto -c -k --sequesterRsrc --keepParent "$OUT_DIR/app/Nosferato Last Delivery.app" "$OUT_DIR/Nosferato-Last-Delivery-macOS.app.zip"
echo "macOS export ready in $OUT_DIR"
