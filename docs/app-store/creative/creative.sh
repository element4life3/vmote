#!/bin/bash
# Renders the App Store creative assets from creative.html into drafts/ (not committed): the header (3840 x 1646) and
# the search results image (3840 x 2560), each plain and with Apple's art safe area outlined (-safe).
# Usage: docs/app-store/creative/creative.sh   (needs Google Chrome; loads Inter from Google Fonts)
cd "$(dirname "$0")"
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
PROFILE=$(mktemp -d)
mkdir -p drafts
# shoot <variant> <height> <safe: 1 or empty>
shoot() {
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
    --window-size="3840,$2" --virtual-time-budget=8000 --allow-file-access-from-files --user-data-dir="$PROFILE" \
    --screenshot="$PWD/drafts/$1${3:+-safe}.png" "file://$PWD/creative.html?v=$1${3:+&safe=1}" >/dev/null 2>&1
}
for v in h1 h2 h3 h4 h5 h6 h7; do shoot $v 1646; shoot $v 1646 1; done
for v in s1 s2 s3 s4; do shoot $v 2560; shoot $v 2560 1; done
rm -rf "$PROFILE"
# The two chosen for the App Store: h7 as the header (user, 2026-11-25; it replaced h2), s4 as the search image (2026-11-14).
cp drafts/h7.png vmote-header.png
cp drafts/s4.png vmote-search.png
