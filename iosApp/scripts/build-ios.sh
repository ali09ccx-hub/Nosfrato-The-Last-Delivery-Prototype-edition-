#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
IOS_DIR="$(dirname "$SCRIPT_DIR")"
cd "$IOS_DIR"

if ! command -v xcodegen >/dev/null 2>&1; then
  echo "ERROR: xcodegen not found. Install via: brew install xcodegen" >&2
  exit 1
fi

for asset in \
  "Nosferato/Resources/img_manor_title_1796981845055.jpg" \
  "Nosferato/Resources/ic_nosferato_logo_black_1797327927448.jpg" \
  "Nosferato/Resources/img_skybox_night_1797168480533.jpg" \
  "Nosferato/Resources/disc_track_1.mp3" \
  "Nosferato/Resources/disc_track_2.mp3"
do
  if [ ! -s "$asset" ]; then
    echo "ERROR: Required iOS game asset missing or empty: $IOS_DIR/$asset" >&2
    exit 1
  fi
done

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
if [ ! -d "$APP_PATH" ]; then
  echo "ERROR: Archived Nosferato.app missing at $APP_PATH" >&2
  exit 1
fi

for bundled in \
  "img_manor_title_1796981845055.jpg" \
  "ic_nosferato_logo_black_1797327927448.jpg" \
  "img_skybox_night_1797168480533.jpg" \
  "disc_track_1.mp3" \
  "disc_track_2.mp3"
do
  if [ ! -s "$APP_PATH/$bundled" ]; then
    echo "ERROR: Asset was not copied into Nosferato.app bundle: $bundled" >&2
    ls -la "$APP_PATH" >&2 || true
    exit 1
  fi
done

if [ ! -s "$APP_PATH/Nosferato" ]; then
  echo "ERROR: Compiled iOS executable binary missing or empty: $APP_PATH/Nosferato" >&2
  ls -la "$APP_PATH" >&2 || true
  exit 1
fi

cp -R "$APP_PATH" "$OUT_DIR/Payload/"
IPA_PATH="$OUT_DIR/Nosferato-Last-Delivery-iOS-unsigned.ipa"
(cd "$OUT_DIR" && zip -r -q "Nosferato-Last-Delivery-iOS-unsigned.ipa" Payload)
if [ ! -s "$IPA_PATH" ]; then
  echo "ERROR: Unsigned IPA was not generated: $IPA_PATH" >&2
  exit 1
fi
IPA_BYTES="$(wc -c < "$IPA_PATH" | tr -d ' ')"
if [ "$IPA_BYTES" -lt 2000000 ]; then
  echo "ERROR: Generated IPA is suspiciously small ($IPA_BYTES bytes); required bundled assets or binary may be missing." >&2
  exit 1
fi

ls -lh "$IPA_PATH"
unzip -l "$IPA_PATH" | tail -n 20
echo "iOS build artifacts (unsigned archive + IPA with bundled game assets, ${IPA_BYTES} bytes) ready in $OUT_DIR"
echo "NOTE: IPA is intentionally unsigned (CODE_SIGNING_ALLOWED=NO) and requires Apple Developer signing credentials/Provisioning Profile for device install or App Store submission."
