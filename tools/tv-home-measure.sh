#!/usr/bin/env bash
# Measures TV Home's frame times on a real television with the profile build (R8, not debuggable, own package).
#   tools/tv-home-measure.sh [--no-build] <adb-serial>      e.g. tools/tv-home-measure.sh 192.168.1.40:5555
# The profile build installs beside the real app as codes.afk.velvet.profile and never touches codes.afk.velvet. Its
# data is kept (install -r, no clear): set it up once on the TV (restore a backup in Settings), so Home has real rows.
# Each journey is driven with the remote's keys and reports p50/p90/p95/p99 frame times, janky frames and the frames
# over 33 ms from `dumpsys gfxinfo`, against the budget for a focus move in a row (docs/ENGINEERING_STANDARDS.md): p90
# at most 16 ms and no frame over 33 ms.
#   Home browse: 15 presses along a row, each left to settle (a new title: its backdrop fades in, its card lights up).
#   Home rows:   down three rows and back up, each settled.
#   Home fast:   twelve presses along a row as fast as the remote sends them, and back.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
pkg=codes.afk.velvet.profile
build=1 serial=""
for arg in "$@"; do
  case "$arg" in
    --no-build) build=0 ;;
    *) serial="$arg" ;;
  esac
done
if [ -z "$serial" ]; then
  echo "Usage: tools/tv-home-measure.sh [--no-build] <adb-serial>" >&2
  exit 2
fi
adb_() { adb -s "$serial" "$@"; }
key() { adb_ shell input keyevent "$@"; }
pause() { sleep "$1"; }

if [ "$build" = 1 ]; then
  (cd "$root" && ./gradlew --max-workers=4 :app:assembleProfile -q)
fi
adb_ install -r "$root/app/build/outputs/apk/profile/app-profile.apk" >/dev/null
# Compiled ahead of time, as a real install is after its baseline profile, then started cold on Home.
adb_ shell cmd package compile -m speed -f "$pkg" >/dev/null
adb_ shell am force-stop "$pkg"
adb_ shell am start -W -n "$pkg/codes.afk.velvet.MainActivity" >/dev/null
pause 10

guard() { # stop if another app took the foreground
  if ! adb_ shell dumpsys window | grep mCurrentFocus | grep -q "$pkg"; then
    echo "Another app is in the foreground; stopping." >&2
    exit 1
  fi
}

report() { # name: read gfxinfo for the journey just run, and hold it to the budget
  local out frames janky p50 p90 p95 p99 over33 verdict
  out="$(adb_ shell dumpsys gfxinfo "$pkg")"
  frames=$(echo "$out" | awk '/Total frames rendered/ {print $4; exit}')
  janky=$(echo "$out" | awk '/Janky frames:/ && !/legacy/ {gsub(/[()]/,"",$4); print $3" "$4; exit}')
  p50=$(echo "$out" | awk '/^50th percentile/ {print $3; exit}')
  p90=$(echo "$out" | awk '/^90th percentile/ {print $3; exit}')
  p95=$(echo "$out" | awk '/^95th percentile/ {print $3; exit}')
  p99=$(echo "$out" | awk '/^99th percentile/ {print $3; exit}')
  over33=$(echo "$out" | awk '/^HISTOGRAM:/ {
    for (i = 2; i <= NF; i++) { split($i, b, "ms="); if (b[1] + 0 > 33) n += b[2] }
    print n + 0; exit }')
  verdict=PASS
  local p90ms="${p90%ms}"
  if [ "${p90ms:-0}" -gt 16 ] || [ "$over33" -gt 0 ]; then verdict=FAIL; fi
  printf '| %s | %s | %s | %s | %s | %s | %s | %s | %s |\n' \
    "$1" "$frames" "$p50" "$p90" "$p95" "$p99" "$janky" "$over33" "$verdict"
}

journey() { # name, function
  guard
  adb_ shell dumpsys gfxinfo "$pkg" reset >/dev/null
  "$2"
  pause 1.5
  report "$1"
}

home_browse() {
  for _ in $(seq 15); do key KEYCODE_DPAD_RIGHT; pause 1.3; done
}
home_rows() {
  for _ in 1 2 3; do key KEYCODE_DPAD_DOWN; pause 1.3; done
  for _ in 1 2 3; do key KEYCODE_DPAD_UP; pause 1.3; done
}
home_fast() { # one `input` call per direction: twelve key presses back to back
  # shellcheck disable=SC2046
  key $(printf 'KEYCODE_DPAD_RIGHT %.0s' $(seq 12))
  pause 2
  # shellcheck disable=SC2046
  key $(printf 'KEYCODE_DPAD_LEFT %.0s' $(seq 12))
  pause 2
}

key KEYCODE_DPAD_DOWN # from Play into the first row
pause 2
echo "| Journey | Frames | p50 | p90 | p95 | p99 | Janky | Over 33 ms | Budget |"
echo "| --- | --- | --- | --- | --- | --- | --- | --- | --- |"
journey "Home browse, 15 presses" home_browse
journey "Home rows, down 3 and up 3" home_rows
journey "Home fast, 12 presses each way" home_fast
