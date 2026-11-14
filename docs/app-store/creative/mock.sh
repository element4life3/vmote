#!/bin/bash
# Renders mock.html into drafts/: a header and a search image as they'd sit on an iPhone, light and dark.
# Usage: docs/app-store/creative/mock.sh [header] [search]   (defaults: h2 s1; run creative.sh first)
cd "$(dirname "$0")"
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
PROFILE=$(mktemp -d)
H=${1:-h2}; S=${2:-s1}
for mode in light dark; do
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=2 \
    --window-size=1000,980 --virtual-time-budget=5000 --allow-file-access-from-files --user-data-dir="$PROFILE" \
    --screenshot="$PWD/drafts/mock-$H-$S-$mode.png" \
    "file://$PWD/mock.html?h=$H&s=$S$([ $mode = dark ] && echo '&dark=1')" >/dev/null 2>&1
done
rm -rf "$PROFILE"
