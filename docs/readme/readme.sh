#!/bin/bash
# Renders readme.html's three views:
#   hero.png            3200 x 1200  the top of README.md (shown at 1600 x 600)
#   screens.png         3200 x 1520  the screenshot strip in README.md
#   social-preview.png  1280 x 640   GitHub's social preview (Settings > General > Social preview)
# Usage: docs/readme/readme.sh   (needs Google Chrome; loads Inter from Google Fonts)
cd "$(dirname "$0")"
render() {  # view, width, height, scale, output
  PROFILE=$(mktemp -d)
  "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --hide-scrollbars \
    --force-device-scale-factor="$4" --window-size="$2,$3" --virtual-time-budget=8000 --allow-file-access-from-files \
    --user-data-dir="$PROFILE" --screenshot="$PWD/$5" "file://$PWD/readme.html?view=$1" >/dev/null 2>&1
  rm -rf "$PROFILE"
}
render hero 1600 600 2 hero.png
render screens 1600 760 2 screens.png
render social 1280 640 1 social-preview.png
