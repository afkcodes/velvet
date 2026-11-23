#!/usr/bin/env bash
# Measures Velvet's frame times on a real phone with the profile build (R8, not debuggable, own package).
#   tools/profile-measure.sh [--no-build] [adb-serial]
# The profile build installs beside the real app as codes.afk.velvet.profile and never touches codes.afk.velvet.
# Every run clears the profile app's data and runs first-run setup (the sample add-on over adb reverse, then Cinemeta
# for titles' details), so each run starts from the same state: no watch history, three sample films on Home.
# Journeys use coordinates for a 1080x2400 portrait phone (the POCO F4); the sample add-on must be served:
#   tools/dev-addon/serve.sh &   (this script runs adb reverse itself, serving is up to you)
# Prints p50/p90/p95/p99 frame times, janky frames and GPU p95 per journey, from `dumpsys gfxinfo`. The player is three
# journeys in one session (start, the controls, leave), so turning the screen is not counted as the controls' cost.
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
adb_() { adb ${serial:+-s "$serial"} "$@"; }
tap() { adb_ shell input tap "$1" "$2"; }
swipe() { adb_ shell input swipe "$@"; }
pause() { sleep "$1"; }

if [ "$build" = 1 ]; then
  (cd "$root" && ./gradlew --max-workers=4 :app:assembleProfile -q)
fi
apk="$root/app/build/outputs/apk/profile/app-profile.apk"
adb_ install -r "$apk" >/dev/null
adb_ reverse tcp:7070 tcp:7070 >/dev/null

# Compile ahead of time as a real install would be after baseline profiles, then start cold.
adb_ shell cmd package compile -m speed -f "$pkg" >/dev/null
adb_ shell pm clear "$pkg" >/dev/null # only the profile package: the real app is never touched
adb_ shell monkey -p "$pkg" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
pause 4

add_addon() { # link
  tap 360 1334; pause 1; adb_ shell input text "$1"; pause 1
  tap 540 1467; pause 4 # Add floats above the keyboard
}
add_setup() {
  add_addon 'http://127.0.0.1:7070/manifest.json'
  add_addon 'https://v3-cinemeta.strem.io/manifest.json' # titles' details come from Cinemeta
  tap 540 2234; pause 5 # Continue
}
add_setup

guard() { # stop if another app took the foreground
  if ! adb_ shell dumpsys window | grep mCurrentFocus | grep -q "$pkg"; then
    echo "Another app is in the foreground; stopping." >&2
    exit 1
  fi
}

report() { # name: read gfxinfo for the journey just run
  local out
  out="$(adb_ shell dumpsys gfxinfo "$pkg")"
  local frames janky p50 p90 p95 p99 gpu
  frames=$(echo "$out" | awk '/Total frames rendered/ {print $4}')
  janky=$(echo "$out" | awk '/Janky frames:/ && !/legacy/ {gsub(/[()]/,"",$4); print $3" "$4; exit}')
  p50=$(echo "$out" | awk '/^50th percentile/ {print $3; exit}')
  p90=$(echo "$out" | awk '/^90th percentile/ {print $3; exit}')
  p95=$(echo "$out" | awk '/^95th percentile/ {print $3; exit}')
  p99=$(echo "$out" | awk '/^99th percentile/ {print $3; exit}')
  gpu=$(echo "$out" | awk '/^95th gpu percentile/ {print $4; exit}')
  printf '| %s | %s | %s | %s | %s | %s | %s | %s |\n' "$1" "$frames" "$p50" "$p90" "$p95" "$p99" "$janky" "$gpu"
}

journey() { # name, function
  guard
  adb_ shell dumpsys gfxinfo "$pkg" reset >/dev/null
  "$2"
  pause 1
  report "$1"
}

home_flings() {
  for _ in 1 2 3 4 5; do
    swipe 540 2000 540 600 250; pause 1.2
    swipe 540 600 540 2000 250; pause 1.2
  done
}
hero_swipes() {
  for i in 1 2 3 4 5 6; do
    swipe 900 1000 180 1000 200; pause 1.2
    swipe 180 1000 900 1000 200; pause 1.2
  done
}
tab_switches() {
  for _ in 1 2 3 4; do
    tap 596 2268; pause 1.2 # Search
    tap 736 2268; pause 1.2 # Library
    tap 400 2268; pause 1.2 # Home
  done
}
settings_back_swipe() {
  for _ in 1 2 3 4 5; do
    tap 976 152; pause 1.5
    swipe 4 1200 800 1200 220; pause 1.5
  done
}
title_open_back() {
  for _ in 1 2 3 4 5; do
    tap 600 1800; pause 2.5 # Tears of Steel's card
    tap 104 148; pause 1.5  # the back circle
  done
}
open_player() {
  tap 600 1800; pause 3
  tap 570 1436; pause 9 # Play, landscape player starts
}
leave_player() {
  adb_ shell input keyevent KEYCODE_BACK; pause 2 # to the title page
  tap 104 148; pause 1.5                           # to Home
}
player_controls() {
  for _ in $(seq 12); do
    # Shows or hides the controls: a tap on the film left of the transport (the middle is Play while they are up).
    adb_ shell input tap 480 540; pause 1.5
  done
}

echo "| Journey | Frames | p50 ms | p90 ms | p95 ms | p99 ms | Janky | GPU p95 ms |"
echo "| --- | --- | --- | --- | --- | --- | --- | --- |"
journey "Home, 5 flings" home_flings
journey "Hero, 12 swipes" hero_swipes
journey "Tab switches x4" tab_switches
journey "Settings push, back swipe x5" settings_back_swipe
journey "Title page open and back x5" title_open_back
journey "Player start (Tears of Steel)" open_player
journey "Player controls x12" player_controls
journey "Player leave, to Home" leave_player
