#!/usr/bin/env bash
# Serves the Velvet samples add-on from this Mac to a phone or TV over adb (development only).
#   tools/dev-addon/serve.sh [adb-serial]
# Then add http://127.0.0.1:7070/manifest.json in Velvet's setup. Debug builds allow cleartext to 127.0.0.1 only.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
port=7070
adb ${1:+-s "$1"} reverse tcp:$port tcp:$port
echo "Add-on: http://127.0.0.1:$port/manifest.json (Ctrl-C to stop)"
exec python3 -m http.server $port --bind 127.0.0.1 --directory "$here/addon"
