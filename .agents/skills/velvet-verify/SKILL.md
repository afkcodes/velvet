---
name: velvet-verify
description: The verification loop every Velvet change must pass before it is reported done - format, static checks, unit and screenshot tests, a D-pad walk on the Fire TV and a check on the POCO phone (real devices, never emulators), a phone check, performance checks for list or focus work, and the final report format (what changed, how it was verified, what was not). Use at the end of every task, and whenever you are about to say a change works.
---

# Verify a Velvet change

Never report a change as working because it compiles. Run the loop that fits the change and
report exactly what you ran and saw.

## 1. Always

```sh
./gradlew spotlessApply
./gradlew check            # Android Lint, detekt (+ Compose rules), unit tests, Roborazzi verify
tools/sync-agent-skills.sh --check   # only if you touched .agents/skills
```

Fix causes. Never suppress a lint/detekt finding, skip a test, or re-record a screenshot baseline
just to get green. If a suppression is truly right, add it with a comment saying why and mention it
in the report.

## 2. Quality pass

Read your diff against the quality bar in `docs/ENGINEERING_STANDARDS.md`:
- Performant: nothing new on the main thread; no unstable parameters on screen composables; lazy
  items keyed.
- Clean: follows the existing pattern; small units; no dead code; names and comments say why.
- Modular: no new cross-module dependency the architecture doesn't allow; new public API is
  deliberate and minimal.
- Extendable without speculation: any new interface has a second implementation or a test fake
  today.
- Maintainable: tests pin the behaviour; docs and ADRs changed with the code.
Fix what fails before reporting; mention any trade-off you made in the report.

## 3. Logic changes

- A failing test existed before the fix (for bugs) or before the code (for features); it passes
  now. Name the test(s) in the report.
- ViewModels: every new event has a Turbine test of the state sequence.

## 4. UI changes

1. Screenshot tests for each state you touched (loading, empty, error, partial, full) on TV
   (960x540 dp) and phone (412x915 dp). If the change is intended, record with
   `./gradlew recordRoborazziDebug`, then **open and look at** every changed image
   (`build/outputs/roborazzi/` diff images) before accepting.
2. Check against the `velvet-design-system` checklist: tokens, type, button shapes, solid icons, no
   focus borders, nothing overlapping or clipped when focused, contrast. (There is no design spec
   or mockup right now, ADR 0014: the look changes only on the owner's direction.)
3. Run it on the real devices, never an emulator. TV: the Fire TV over `adb connect <ip>:5555`; build and
   install with the `android-cli` skill or `./gradlew :app:installDebug`. Walk the journey with
   key events (`tv-focus-and-dpad`), screenshot each step with `adb exec-out screencap -p`.
   Phone: the POCO over wireless debugging (`adb pair`, then `adb connect`), portrait and
   landscape, check insets. If a device isn't reachable, say so in the report; don't substitute
   an emulator.

## 5. Performance-sensitive changes

Lists, focus effects, animations, image loading, startup or playback start:
- Review against `jetpack-compose-performance` (keys, contentType, deferred reads, stability).
- Run the relevant macrobenchmark on a release build (`./gradlew :benchmark:connectedCheck`) when
  a device is available and compare with the budgets in `docs/ENGINEERING_STANDARDS.md`.

## 6. Playback changes

On the Fire TV (or the device that has the capability): play one DV P7 remux, one TrueHD Atmos
and one DD+ Atmos file, check the receiver or TV shows the right format, check frame-rate switching
on a 23.976 file, and check subtitles (SRT, PGS, ASS). Note anything not testable without the
hardware.

## 7. Report

End every task with:

```
Changed: <one line per logical change, with file paths>
Verified: <commands run and result; tests added; screenshots looked at; device and journey walked>
Not verified: <what you could not check and why (no device, no Fire TV, needs home network, …)>
Follow-ups: <only real ones, each with an issue link or a clear next step>
```

Be literal: "check passed (312 tests)", "walked Home → Detail → Back on the Fire TV,
focus restored", "did not test on Fire TV". Never imply a check you didn't run.
