#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
DESKTOP_DIR="$(dirname "$SCRIPT_DIR")"
ROOT_DIR="$(dirname "$DESKTOP_DIR")"

cd "$ROOT_DIR"
./gradlew -p desktop installDist

DIST_LIB="$DESKTOP_DIR/build/install/desktop/lib"
OUT_DIR="$DESKTOP_DIR/build/dist-linux"
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR"

jpackage \
  --type app-image \
  --name "NosferatoLastDelivery" \
  --app-version "2.0.0" \
  --input "$DIST_LIB" \
  --main-jar "desktop-2.0.0.jar" \
  --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
  --dest "$OUT_DIR"

tar -czf "$OUT_DIR/Nosferato-Last-Delivery-Linux-x64.tar.gz" -C "$OUT_DIR" "NosferatoLastDelivery"

if command -v dpkg-deb >/dev/null 2>&1; then
  jpackage \
    --type deb \
    --name "nosferato-last-delivery" \
    --app-version "2.0.0" \
    --vendor "Nosferato Studio" \
    --input "$DIST_LIB" \
    --main-jar "desktop-2.0.0.jar" \
    --main-class "com.nosferato.desktop.NosferatoDesktopMain" \
    --linux-shortcut \
    --dest "$OUT_DIR"
fi

echo "Linux export ready in $OUT_DIR"
