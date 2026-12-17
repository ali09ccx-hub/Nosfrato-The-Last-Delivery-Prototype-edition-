#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IOS_DIR="$(dirname "$SCRIPT_DIR")"
cd "$IOS_DIR"

if ! command -v xcodegen >/dev/null 2>&1; then
  echo "xcodegen not found. Install via: brew install xcodegen"
  exit 1
fi

xcodegen generate --spec project.yml

OUT_DIR="$IOS_DIR/build"
rm -rf "$OUT_DIR"
mkdir -p "$OUT_DIR/Payload"

xcodebuild archive \
  -project Nosferato.xcodeproj \
  -scheme Nosferato \
  -configuration Release \
  -destination "generic/platform=iOS" \
  -archivePath "$OUT_DIR/Nosferato.xcarchive" \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY=""

APP_PATH="$OUT_DIR/Nosferato.xcarchive/Products/Applications/Nosferato.app"
cp -R "$APP_PATH" "$OUT_DIR/Payload/"
(cd "$OUT_DIR" && zip -r -q "Nosferato-Last-Delivery-iOS-unsigned.ipa" Payload)
echo "iOS build artifacts ready in $OUT_DIR"
