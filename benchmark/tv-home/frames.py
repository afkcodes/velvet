"""What TV Home's frames cost on a television, from the runs `tools/tv-home-measure.sh` records.

Usage: frames.py <run dir>...   (each holds, per journey, `<journey>-gfx.txt`, gfxinfo after the journey, and
`<journey>-fs-<n>.txt`, `dumpsys gfxinfo <pkg> framestats` polled through it, each dump the last 120 frames)

Frames are joined by their IntendedVsync, so overlapping dumps count each frame once. Per journey and run:
  missed    gfxinfo's "Number Frame deadline missed": frames the screen did not get in time.
  app work  what Velvet itself spent on a frame: the UI thread (HandleInputStart -> SyncQueued: input, animation,
            composition, layout, recording the drawing) and the RenderThread before the swap (SyncStart ->
            SwapBuffers: uploads and issuing the GPU's commands), p50/p90 ms. Not the swap: some televisions' display
            pipelines block every animated frame's eglSwapBuffers about a vsync (the 2018 Sony does), so gfxinfo's own
            frame times never fall under ~24 ms there, whatever the app does.
  late      a frame finished more than 1.5 vsyncs after the one before it, within one animation (a gap over 100 ms
            starts a new one).
  heaviest  the frames with the most app work, one per press of the journey (15 for browse, 6 for rows, 24 for fast),
            median/max ms: on browse, the frames where the hero changes.
  slowest   as many frames, the slowest from the intended vsync to the frame's end, median/max ms. On a television
            whose pipeline backs up these are mostly frames that waited (to start, for the RenderThread, for a buffer),
            not the heaviest.
A last row per journey is the median of the runs.
"""
import glob
import os
import re
import statistics
import sys

VSYNC = 16.67
JOURNEYS = {"browse": 15, "rows": 6, "fast": 24}


def frames_of(path):
    header = None
    for line in open(path):
        line = line.strip()
        if line.startswith("Flags,"):
            header = [h for h in line.split(",") if h]
            continue
        if header and line and line[0].isdigit() and "," in line:
            parts = [p for p in line.split(",") if p != ""]
            if len(parts) < len(header):
                continue
            row = dict(zip(header, map(int, parts)))
            if row["Flags"] == 0:
                yield row


def pct(values, share):
    ordered = sorted(values)
    return ordered[min(len(ordered) - 1, int(len(ordered) * share))] if ordered else 0.0


def ms(start, end):
    return (end - start) / 1e6


def missed_of(path):
    for line in open(path):
        found = re.match(r"Number Frame deadline missed: (\d+)", line.strip())
        if found:
            return int(found.group(1))
    return 0


def journey(run, name):
    frames = {}
    for path in glob.glob(os.path.join(run, f"{name}-fs-*.txt")):
        for row in frames_of(path):
            frames[row["IntendedVsync"]] = row
    rows = [frames[k] for k in sorted(frames)]
    ui = [ms(r["HandleInputStart"], r["SyncQueued"]) for r in rows]
    rt = [ms(r["SyncStart"], r["SwapBuffers"]) for r in rows]
    work = [a + b for a, b in zip(ui, rt)]
    presses = JOURNEYS[name]
    heaviest = sorted(work, reverse=True)[:presses]
    slowest = sorted((ms(r["IntendedVsync"], r["FrameCompleted"]) for r in rows), reverse=True)[:presses]
    late = 0
    for before, after in zip(rows, rows[1:]):
        gap = ms(before["FrameCompleted"], after["FrameCompleted"])
        if VSYNC * 1.5 < gap < 100:
            late += 1
    return {
        "frames": len(rows),
        "missed": missed_of(os.path.join(run, f"{name}-gfx.txt")),
        "work50": pct(work, 0.5),
        "work90": pct(work, 0.9),
        "ui50": pct(ui, 0.5),
        "ui90": pct(ui, 0.9),
        "rt50": pct(rt, 0.5),
        "rt90": pct(rt, 0.9),
        "late": late,
        "heavy50": statistics.median(heaviest) if heaviest else 0.0,
        "heavyMax": max(heaviest or [0.0]),
        "slow50": statistics.median(slowest) if slowest else 0.0,
        "slowMax": max(slowest or [0.0]),
    }


def line(name, label, m):
    return (
        f"| {name} | {label} | {m['frames']:.0f} | {m['missed']:.0f} | {m['work50']:.1f} / {m['work90']:.1f} "
        f"| {m['ui50']:.1f} / {m['ui90']:.1f} | {m['rt50']:.1f} / {m['rt90']:.1f} | {m['late']:.0f} "
        f"| {m['heavy50']:.0f} / {m['heavyMax']:.0f} | {m['slow50']:.0f} / {m['slowMax']:.0f} |"
    )


def main(runs):
    print("| Journey | Run | Frames | Deadline missed | App work p50 / p90 | UI p50 / p90 | RenderThread p50 / p90 "
          "| Late | Heaviest median / max | Slowest median / max |")
    print("| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    for name in JOURNEYS:
        measured = [journey(run, name) for run in runs]
        for run, m in zip(runs, measured):
            print(line(name, os.path.basename(os.path.normpath(run)), m))
        if len(measured) > 1:
            median = {key: statistics.median(m[key] for m in measured) for key in measured[0]}
            print(line(name, "**median**", median))


if __name__ == "__main__":
    main(sys.argv[1:])
