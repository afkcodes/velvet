# TV Home bisect (temporary)

A measuring tool, to find what makes a frame of TV Home slow on a television's GPU: the profile build
(`codes.afk.velvet.profile`) can leave parts of Home out, chosen with a system property, so each one's cost is the
difference it makes to the frame. Debug and release builds never switch anything off: the reader is only in
`app/src/profile/`, and with nothing switched off every part is drawn exactly as before. Remove it once the cause is
found (see the end).

## The switches

| Switch | What goes | Where |
| --- | --- | --- |
| `backdrop` | The hero backdrop pictures (the page colour shows) | `TvBackdrop` (`feature/home`) |
| `shades` | The shades over the backdrop (the one-pass `ComposeShader`) | `TvBackdrop` → `artShades` |
| `cardClip` | Cards' rounded corners: clipped to their rectangle instead | `ProjectorCardEffect.surface` |
| `cardDim` | The dimming of unfocused cards: a colour filter on a graphics layer, which draws each dimmed card through a buffer of its own (likely the 212 x 318 card layers in the traces) | `ProjectorCardEffect.surface` |
| `cardArt` | Cards' pictures: each card is its flat colour | `TvCard` (`core/designsystem`) |
| `halo` | The light behind the focused card | `ProjectorCardEffect.frame` → `ProjectorHalo` |
| `glint` | The glint that sweeps a card as it takes focus | `ProjectorCardEffect.surface` |
| `focusScale` | The focused card's growth | `ProjectorCardEffect.frame` |
| `heroText` | The hero's kicker, logo or name, facts and plot (the buttons stay) | `TvHero` (`feature/home`) |
| `rowsFade` | The fade of rows above the focused one: they go and come back at once | `TvRows` (`core/ui`) |

The card switches act on Projector, the TV's focus style: check that Settings has it. Projector draws no shadow or
elevation on cards (its only light is `halo`), so there is no `cardShadow`. Not switchable because they cost nothing
while the rows are browsed: the lift shadow of buttons and top-bar tabs (only on the focused one), and the hero's soft
blur (Android 12 and later only). The switches act wherever those parts are drawn, so measure on Home only.

## Set a switch and restart

The property is read once, as the app starts: restart after every change. It lasts until the TV restarts. Names are
separated by commas, any number of them, in one value of at most 91 characters (all ten fit).

```sh
TV=192.168.1.40:5555                 # the TV's adb address
PKG=codes.afk.velvet.profile
./gradlew --max-workers=4 :app:assembleProfile
adb -s $TV install -r app/build/outputs/apk/profile/app-profile.apk
adb -s $TV shell cmd package compile -m speed -f $PKG

adb -s $TV shell setprop debug.velvet.perf.off shades,cardDim     # what to leave out
adb -s $TV shell am force-stop $PKG
adb -s $TV shell am start -W -n $PKG/codes.afk.velvet.MainActivity
adb -s $TV logcat -d -s VelvetPerf   # "TV Home bisect: off [shades, cardDim] ..."; a typo is a warning

adb -s $TV shell setprop debug.velvet.perf.off '""'               # everything back on
```

## Measure

Each run: set the switch, restart, wait for Home's rows, go down into the first row, then record while the D-pad walks.
With your atrace and monkey script (here a walk right along a row, 700 ms a press):

```sh
{ printf 'type= raw events\ncount= 1\nspeed= 1.0\nstart data >>\n'
  for _ in $(seq 20); do printf 'DispatchPress(KEYCODE_DPAD_RIGHT)\nUserWait(700)\n'; done; } > home-walk.monkey
adb -s $TV push home-walk.monkey /data/local/tmp/

OFF=cardDim
adb -s $TV exec-out atrace -a $PKG -b 32768 -t 20 gfx view sched freq > home-$OFF.atrace &
sleep 1; adb -s $TV shell monkey -p $PKG -f /data/local/tmp/home-walk.monkey 1; wait
```

Open the trace at ui.perfetto.dev and compare the render thread's swap against the run with nothing off:

```sql
select s.name, count(*) as frames, round(avg(s.dur) / 1e6, 2) as avg_ms, round(max(s.dur) / 1e6, 2) as max_ms
from slice s join thread_track tt on s.track_id = tt.id join thread t using (utid) join process p using (upid)
where p.name like 'codes.afk.velvet.profile%' and t.name = 'RenderThread'
  and (s.name like 'DrawFrame%' or s.name like 'eglSwapBuffers%' or s.name in ('queueBuffer', 'dequeueBuffer'))
group by s.name order by s.name;
```

Or frame times from `dumpsys gfxinfo` for every switch in turn, with `tools/tv-home-measure.sh` (it reinstalls,
restarts and walks Home itself):

```sh
for off in '' backdrop shades cardClip cardDim cardArt halo glint focusScale heroText rowsFade; do
  adb -s $TV shell setprop debug.velvet.perf.off "\"$off\""
  echo "## off: ${off:-nothing}"; tools/tv-home-measure.sh --no-build $TV
done
```

## Removing it

Delete `core/designsystem/.../perf/` and its test, `app/src/profile/kotlin/codes/afk/velvet/perf/`, the
`PerfSwitchesReader` provider in `app/src/profile/AndroidManifest.xml` and this file, and every
`PerfSwitches.isOn` (`grep -rn PerfSwitch --include=*.kt .`), keeping the branch that draws.
