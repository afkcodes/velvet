#!/bin/bash
# usage: tools/shot.sh <hash> <out.png> [width] [height] [wait-ms]
DIR="$(cd "$(dirname "$0")/.." && pwd)"
W=${3:-1990}; H=${4:-1180}; WAIT=${5:-5000}
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu --hide-scrollbars \
  --allow-file-access-from-files --virtual-time-budget=$WAIT --window-size=$W,$H --screenshot="$2" \
  "file://$DIR/_preview.html#$1" >/dev/null 2>&1
echo "$2"
