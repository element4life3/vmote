#!/bin/bash
# Frames the raw foldable screenshots in raw/ into screenshots/, at the sizes Google Play's Foldable
# section takes (required from April 2027): one 1:1 unfolded, one 4:3 unfolded, one 10:16 folded.
# Usage: docs/play-store/graphics/foldable.sh   (needs Google Chrome; loads the Inter font from Google Fonts)
#
# It uses the App Store frame page (../../app-store/frame.html), which looks for shots in its own
# raw/ folder, so each shot is given as a path from there back to this one.
#
# The raw shots are from the "Fold" emulator (Pixel 9 Pro Fold) with tools/fake-projector/fakeproj.py,
# two scenes and volume presets on, the status bar in demo mode, and the screen set to each shape:
#   1:1 unfolded   adb shell wm size 2076x2076; adb shell wm density 384
#   4:3 unfolded   adb shell wm size 2076x1557; adb shell wm density 324
#   10:16 folded   adb emu fold; adb shell wm size 1080x1728; adb shell wm density 360
cd "$(dirname "$0")"
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
PROFILE=$(mktemp -d)
enc() { python3 -c "import sys, urllib.parse; print(urllib.parse.quote(sys.argv[1]))" "$1"; }
# frame <out> <shot> <w> <h> <screen width> <corner radius> <caption height> <headline size> <line 1> <line 2> <sub>
frame() {
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
    --window-size="$3,$4" --virtual-time-budget=8000 --allow-file-access-from-files --user-data-dir="$PROFILE" \
    --screenshot="$PWD/screenshots/$1.png" \
    "file://$PWD/../../app-store/frame.html?shot=../../play-store/graphics/raw/$2&w=$3&h=$4&sw=$5&r=$6&top=$7&fs=$8&l1=$(enc "$9")&l2=$(enc "${10}")&sub=$(enc "${11}")" >/dev/null 2>&1
}
frame foldable_1_unfolded fold-square-Remote.png 2106 2106 1500 56 440 130 "Unfold for"        "the full control deck" "Remote, picture mode, black level and scenes together"
frame foldable_2_picture  fold-wide-Picture.png  2688 2016 1900 56 410 124 "Picture modes for" "what's playing"        "SDR, HDR, HDR10+ and Dolby Vision"
frame foldable_3_folded   fold-outer-Remote.png  1260 2016  880 64 430  92 "A compact remote"  "on the outer screen"   "For Valerion projectors · Unofficial app"
frame foldable_4_status   fold-square-Status.png 2106 2106 1500 56 440 130 "See exactly"       "what's playing"        "Signal, HDR format, audio, laser and temperatures"
rm -rf "$PROFILE"
