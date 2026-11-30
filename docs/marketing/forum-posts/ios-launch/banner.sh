#!/bin/bash
# Renders banner.html to vmote-ios-launch-banner.png (3200 x 1200, shown at 1600 x 600).
# Usage: docs/marketing/forum-posts/ios-launch/banner.sh   (needs Google Chrome; loads Inter from Google Fonts)
cd "$(dirname "$0")"
PROFILE=$(mktemp -d)
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --hide-scrollbars \
  --force-device-scale-factor=2 --window-size=1600,600 --virtual-time-budget=8000 --allow-file-access-from-files \
  --user-data-dir="$PROFILE" --screenshot="$PWD/vmote-ios-launch-banner.png" "file://$PWD/banner.html" >/dev/null 2>&1
rm -rf "$PROFILE"
