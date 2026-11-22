#!/usr/bin/env bash
# Renders tv-banner.html into the app's TV banner at every density (needs Google Chrome and network for Mona Sans).
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
res="$here/../../app/src/main/res"
chrome="/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"
for spec in mdpi:0.5 hdpi:0.75 xhdpi:1 xxhdpi:1.5; do
  density="${spec%%:*}"; scale="${spec##*:}"
  mkdir -p "$res/drawable-$density"
  "$chrome" --headless=new --disable-gpu --hide-scrollbars --allow-file-access-from-files \
    --force-device-scale-factor="$scale" --virtual-time-budget=8000 --window-size=640,360 \
    --screenshot="$res/drawable-$density/tv_banner.png" "file://$here/tv-banner.html" >/dev/null 2>&1
  echo "drawable-$density/tv_banner.png"
done
