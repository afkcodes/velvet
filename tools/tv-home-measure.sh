#!/usr/bin/env bash
# Measures TV Home's frames on a real television with the profile build (R8, not debuggable, own package).
#   tools/tv-home-measure.sh [--no-build] [--apk FILE] [--runs N] [--out DIR] <adb-serial>
#   e.g. tools/tv-home-measure.sh --runs 3 --out /tmp/home-main 192.168.1.8:5555
# The profile build installs beside the real app as codes.afk.velvet.profile and never touches codes.afk.velvet. Its
# data is kept (install -r, no clear): set it up once on the TV (restore a backup in Settings), so Home has real rows.
# It is compiled ahead of time (`-m speed -f`), as a real install is after its baseline profile. --apk installs that
# APK instead of building (a build of another commit, to compare); --no-build installs the last build.
#
# Each run starts Home cold, goes Down from Play into the first row and drives three journeys with the fixed monkey
# scripts in benchmark/tv-home/ (monkey sends every key from one process, so presses keep their timing; `input
# keyevent` starts a JVM for each):
#   browse  15 presses Right along the row, 1.3 s apart: each one settles (the hero follows, the card lights up).
#   rows    Down three rows and back Up, 1.3 s apart.
#   fast    twelve presses Right 90 ms apart, then twelve Left.
# Through each journey `dumpsys gfxinfo framestats` is polled every second, and gfxinfo read after it; then
# benchmark/tv-home/frames.py prints, per journey and run, the frames whose deadline was missed and the app's own work
# per frame (UI thread and RenderThread), which is what to compare before and after a change (see frames.py).
# Nothing runs while someone else uses the TV: it waits for its home screen and for nothing to be playing.
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
scripts="$root/benchmark/tv-home"
pkg=codes.afk.velvet.profile
build=1 apk="" runs=3 out="" serial=""
while [ $# -gt 0 ]; do
  case "$1" in
    --no-build) build=0 ;;
    --apk) apk="$2"; shift ;;
    --runs) runs="$2"; shift ;;
    --out) out="$2"; shift ;;
    *) serial="$1" ;;
  esac
  shift
done
if [ -z "$serial" ]; then
  echo "Usage: tools/tv-home-measure.sh [--no-build] [--apk FILE] [--runs N] [--out DIR] <adb-serial>" >&2
  exit 2
fi
out="${out:-$(mktemp -d -t tv-home)}"
adb_() { adb -s "$serial" "$@"; }

if [ -z "$apk" ]; then
  if [ "$build" = 1 ]; then (cd "$root" && ./gradlew --max-workers=4 :app:assembleProfile -q); fi
  apk="$root/app/build/outputs/apk/profile/app-profile.apk"
fi
foreground() { adb_ shell dumpsys window | grep -m1 mCurrentFocus || true; }
playing() { adb_ shell dumpsys media_session | grep -c "state=3," || true; }

wait_for_idle_tv() { # the TV on its home screen (or on Velvet Profile) and nothing playing
  local home
  home="$(adb_ shell cmd package resolve-activity --brief -a android.intent.action.MAIN \
    -c android.intent.category.HOME | tail -1 | cut -d/ -f1)"
  until foreground | grep -q -e "$home" -e "$pkg" && [ "$(playing)" = 0 ]; do
    echo "The TV is in use; checking again in a minute." >&2
    sleep 60
  done
}

guard() { # stop if another app took the foreground
  if ! foreground | grep -q "$pkg"; then
    echo "Another app is in the foreground; stopping." >&2
    adb_ shell am force-stop "$pkg"
    exit 1
  fi
}

wait_for_idle_tv
adb_ install -r "$apk" >/dev/null
adb_ shell cmd package compile -m speed -f "$pkg" >/dev/null
for script in "$scripts"/*.monkey; do adb_ push "$script" /data/local/tmp/ >/dev/null; done

journey() { # name, run directory
  local name="$1" dir="$2" n=0 monkey
  guard
  adb_ shell dumpsys gfxinfo "$pkg" reset >/dev/null
  adb_ shell monkey -f "/data/local/tmp/$name.monkey" 1 >/dev/null 2>&1 &
  monkey=$!
  while kill -0 "$monkey" 2>/dev/null; do
    sleep 1
    n=$((n + 1))
    adb_ shell dumpsys gfxinfo "$pkg" framestats >"$dir/$name-fs-$n.txt"
  done
  sleep 1
  adb_ shell dumpsys gfxinfo "$pkg" framestats >"$dir/$name-gfx.txt"
}

for run in $(seq "$runs"); do
  dir="$out/run-$run"
  mkdir -p "$dir"
  wait_for_idle_tv
  adb_ shell am force-stop "$pkg"
  adb_ shell am start -W -n "$pkg/codes.afk.velvet.MainActivity" >/dev/null
  sleep 12
  guard
  adb_ shell monkey -f /data/local/tmp/down.monkey 1 >/dev/null 2>&1 # from Play into the first row
  for name in browse rows fast; do journey "$name" "$dir"; done
  adb_ shell am force-stop "$pkg"
done
adb_ shell input keyevent KEYCODE_HOME # leave the TV on its home screen

echo "Runs in $out"
python3 -I "$scripts/frames.py" "$out"/run-*
