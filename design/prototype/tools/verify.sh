#!/bin/bash
# Focuses every focusable on every TV screen in all three focus styles and reports overlaps,
# clipping and margin bleed; also checks every TV and phone screen at rest.
# usage: tools/verify.sh   (run tools/build.py first)
DIR="$(cd "$(dirname "$0")" && pwd)"
"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" --headless=new --disable-gpu \
  --allow-file-access-from-files --virtual-time-budget=20000 --window-size=1990,1180 \
  --dump-dom "file://$DIR/verify.html" 2>/dev/null | python3 -c "
import sys, re, html
d = sys.stdin.read(); m = re.search(r'<pre id=\"out\">(.*?)</pre>', d, re.S)
print(html.unescape(m.group(1)) if m else 'verifier produced no output')"
