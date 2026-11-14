#!/bin/bash
# Frames the raw screenshots in raw/ into screenshots/, at the sizes App Store Connect asks for.
# Usage: docs/app-store/frame.sh   (needs Google Chrome; loads the Inter font from Google Fonts)
cd "$(dirname "$0")"
CHROME="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
PROFILE=$(mktemp -d)
enc() { python3 -c "import sys, urllib.parse; print(urllib.parse.quote(sys.argv[1]))" "$1"; }
# frame <out> <shot> <w> <h> <screen width> <corner radius> <caption height> <line 1> <line 2> <sub> [headline size] [duo: shape or hardware]
frame() {
  "$CHROME" --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
    --window-size="$3,$4" --virtual-time-budget=8000 --allow-file-access-from-files --user-data-dir="$PROFILE" \
    --screenshot="$PWD/screenshots/$1.png" \
    "file://$PWD/frame.html?shot=$2&w=$3&h=$4&sw=$5&r=$6&top=$7&l1=$(enc "$8")&l2=$(enc "$9")&sub=$(enc "${10}")&fs=${11:-0}&duo=${12}" >/dev/null 2>&1
}
# iPhone 6.3" (1206 x 2622), the size App Store Connect's iPhone slot takes. The raw shots are from
# the 6.9" simulator; the frame scales them down.
iphone() { frame "iphone_$1" "iphone-$2.png" 1206 2622 876 88 585 "$3" "$4" "$5"; }
iphone 1_remote   Remote     "Your projector's remote,"  "right on your iPhone"   "For Valerion projectors · Unofficial app"
iphone 2_picture  Picture    "Picture modes for"         "what's playing"         "SDR, HDR, HDR10+ and Dolby Vision"
iphone 3_scenes   Scenes     "One tap sets"              "the whole picture"      "Scenes for sports, movie night and more"
iphone 4_advanced Advanced   "Fine-tune"                 "every detail"           "Laser, black level, motion, gamma and tone mapping"
iphone 5_lens     Lens       "Zoom and focus"            "the lens from your seat" "Plus lens shift on the VisionMaster Max"
iphone 6_status   LensStatus "See exactly"               "what's playing"         "Signal, HDR format, audio, laser and temperatures"
iphone 7_themes   Themes     "Six themes"                "to make it yours"       "Cinema, Midnight, Forest, Crimson, Violet and Slate"
iphone 8_find     Find       "Finds your projector"      "on your Wi-Fi"          "Or enter its IP address"
# iPad 13" (2064 x 2752)
ipad() { frame "ipad_$1" "ipad-$2.png" 2064 2752 1560 44 560 "$3" "$4" "$5"; }
ipad 1_remote Remote     "The full remote,"      "on the big screen" "Remote, picture and advanced controls together"
ipad 2_status LensStatus "See exactly"           "what's playing"    "Signal, HDR format, audio, laser and temperatures"
ipad 3_find   Find       "Finds your projector"  "on your Wi-Fi"     "Or enter its IP address"
# iPhone Duo: the outer screen (1398 x 2034) and the unfolded one, upright (2007 x 2853) and sideways
# (2853 x 2007). App Store Connect takes each at its own size.
# The folded Duo has square corners on the hinge side and round ones on the other (user, 2026-11-14),
# and this shot has volume presets off, so no LEVEL rocker.
frame duo_1_outer    duo-outer-Remote-noLevel.png 1398 2034 990 128 420 "A compact remote" "on the outer screen"   "iPhone Duo, folded" 0 shape
frame duo_2_unfolded duo-upright-Remote.png     2007 2853 1500 60 560 "Unfold for"         "the full control deck" "Remote, picture mode, black level and scenes together"
frame duo_3_sideways duo-side-Remote.png        2853 2007 1960 60 430 "Works whichever way" "you hold it"          "The tabs move to the side" 120
frame duo_4_status   duo-upright-LensStatus.png 2007 2853 1500 60 560 "See exactly"        "what's playing"        "Signal, HDR format, audio, laser and temperatures"
rm -rf "$PROFILE"
