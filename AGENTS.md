# AGENTS.md

Velvet: a private, native Android player for Stremio add-ons, for Fire TV / Android TV and Android
phones, from one APK. Kotlin + Jetpack Compose. Personal use only, private repo. The backend is
AIOStreams on the owner's home server (`infra/`); there is no server of ours.

This file is the single source of instructions for every coding agent (Claude Code, Codex, Gemini,
Cursor, Copilot, Android Studio). `CLAUDE.md` and `GEMINI.md` only import it.

## Read before you change anything

| Read | When |
| --- | --- |
| `docs/ARCHITECTURE.md` | Before adding a class that crosses layers, a module or a dependency |
| `docs/ENGINEERING_STANDARDS.md` | Before writing code: Kotlin, Compose, TV, testing, budgets, definition of done |
| `docs/adr/0020-hanji-design.md`, `docs/design/hanji/` | Before any UI work: Velvet is built in Hanji, the owner's design system (tokens, papers and accents, icons, TV focus); build to the approved mocks and measure on the TV and the phone; change the look only on the owner's direction |
| `docs/adr/` | Decisions already made. Don't relitigate them; propose a new ADR instead |
| `docs/specs/` | Feature specs (`player.md`: every player feature and its phase) before building that feature |
| [Velvet Build Plan](https://claude.ai/artifact/XgoxstMsuCCPCbj2dNzFt6) | Product plan, phases and gates |
| `infra/README.md` | Anything about the home server, AIOStreams, ProtonVPN or Tailscale |

## Commands

```sh
./gradlew spotlessApply                 # format (ktfmt)
./gradlew check                         # lint, detekt, unit + screenshot tests: must pass before you finish
./gradlew :app:assembleDebug            # build
./gradlew recordRoborazziDebug          # record screenshot baselines (only when the change is intended)
./gradlew :benchmark:connectedCheck     # macrobenchmarks / baseline profile on a device
adb shell input keyevent KEYCODE_DPAD_RIGHT   # drive the TV UI (DPAD_UP/DOWN/LEFT/RIGHT/CENTER, BACK)
tools/sync-agent-skills.sh [--check]    # mirror Velvet skills to every agent; --check fails on drift
tools/sync-agent-skills.sh --google     # install or refresh Google's Android skills globally (once per machine)
python3 tools/agent-guard-test.py       # tests for the agent guard hook
python3 infra/netcheck.py               # network block check (run on the home server)
```

The Android project lives in `app/`, `feature/` and `core/`; `docs/`, `infra/` and the skills hold
the rest. Use the `android` CLI (see the `android-cli` skill) for SDK, install and
screenshot tasks. Test on the real devices only, never emulators: the POCO phone over wireless adb
and the Fire TV over `adb connect <ip>:5555`.

## Project map

```
app/                      entry point, Hilt root, TV/phone switch, Nav3 hosts
feature/<name>/           one screen family: ViewModel, ui/tv/, ui/phone/, tests
core/                     model, common, network, addons, database, datastore, data,
                          playback, designsystem, ui, navigation, testing
third_party/              native libraries built from pinned sources by script (ffmpeg/): never edit by hand
benchmark/                macrobenchmarks, baseline profile
build-logic/              convention plugins; versions only in gradle/libs.versions.toml
docs/                     ARCHITECTURE, ENGINEERING_STANDARDS, adr/
infra/                    home server: compose, env examples, netcheck.py
.agents/skills/           Velvet's skills (mirrored to .claude/skills, .android-studio/skills)
tools/                    skill sync, agent guard hook and its tests, google-skills.txt
config/detekt/            detekt rules (thresholds change only through an ADR)
```

## The quality bar

Every change must be highly performant, clean, scalable, modular, extendable and maintainable for
the long run. These are not adjectives: each has concrete rules and build gates in
`docs/ENGINEERING_STANDARDS.md` ("Quality bar"). Read it before writing code. In short: the main
thread only renders; one way to do each thing; small units; dependencies point inward; seams only
at real boundaries; tests that make refactoring safe. When qualities pull against each other,
choose the simpler design that keeps the module seams intact.

## Rules that are never broken

1. **Layers.** Composable → ViewModel → Repository → data source. Composables never touch
   repositories, the network, the database or the player. One immutable `UiState` per screen as a
   `StateFlow`; events go in as function calls.
2. **Modules.** Features never depend on each other. `:core:model`, `:core:common`,
   `:core:network` and `:core:addons` stay pure JVM. Only `:core:playback` sees Media3 and the
   native player modules.
3. **Two layouts.** Every screen has a TV layout (D-pad first) and a phone layout. On TV every
   action works with arrows, OK, long-press OK and Back; focus is never lost or trapped.
4. **Design.** Visual values come only from `:core:designsystem` (Hanji, ADR 0020). Hanji icons:
   outline at rest, solid when active. Buttons are pills, icon buttons circles. TV focus grows and
   takes a ring in the chosen accent; its tint comes from the title's own picture. Nothing overlaps
   or clips when focused. All text meets WCAG AA.
5. **Our own code.** Velvet is the best implementation we can write, not a copy: learn from other
   apps, never copy their code; use libraries through the catalog. Features use the
   `PlayerController` API only; `third_party/` changes only through its build scripts.
6. **Secrets.** Never read, print, log or commit `infra/.env`, `infra/proton.env`,
   `local.properties` or keystores. Manifest URLs and AIOStreams credentials are secrets: stored
   encrypted, redacted in logs.
7. **Dependencies.** Only through `gradle/libs.versions.toml`, only when nothing existing does the
   job, with a reason. Ask the owner before adding a new library family.
8. **Tests.** New logic ships with tests; a bug fix starts with a failing test. Never delete,
   skip or weaken a test, lint or detekt rule to get green.
9. **No speculation.** No abstractions for imagined needs, no dead code, no `TODO` without an issue.
10. **Decisions.** Don't silently change anything decided in `docs/adr/`.
11. **Picture and sound quality.** Velvet never lowers the quality of the picture or the sound it plays. Nothing in its path clips, bands, drops frames, downscales, re-quantizes or resamples where it need not; what the viewer turns on (night mode, dialogue boost, a picture fit) changes only what it says, and with it off the signal passes untouched. The one trade is a lighter release when the connection can't sustain one, which the viewer's settings allow and the player says. Every processing step ships with a test that pins it and a measurement on a real device; a known loss of quality is a bug.

## Ask the owner first

New module; new dependency or permission; Room schema migration; AGP, Kotlin, SDK or NDK changes;
anything in `third_party/`, `infra/`, signing or release config; changing a design decision;
deleting tests or docs.

## How to work

1. Restate the task and find the relevant docs and skills (below).
2. Plan the smallest change that does it; for anything non-trivial, write the plan down first.
3. Logic: write the failing test, then the code. UI: build previews and screenshot tests for TV and
   phone states.
4. Run `./gradlew spotlessApply check`. Fix causes, not symptoms.
5. UI: run it on the real devices (Fire TV and the POCO phone, no emulators) and walk the journey
   with D-pad key events; follow the `velvet-verify` skill.
6. Update `docs/ARCHITECTURE.md` or an ADR in the same change if structure or a
   decision changed.
7. Finish with a short report: what changed, how you verified it (commands, screenshots, device),
   and what you did not verify.

Commit and push verified work without asking the owner (standing instruction); use the `gh` CLI for
GitHub. Work by a delegated agent stays on its branch until the architect reviews it, then lands on
`main` through a pull request (`gh pr create`, squash-merged with `gh pr merge`). Force-pushes still
need the owner. Commits use Conventional Commits (`feat(streams): …`), one logical change each. No AI attribution anywhere: no `Co-Authored-By`
trailer, no "Generated with" line, no session links in commits or pull requests.

## Skills

Load the skill that matches the task before starting.

Project skills live in the repo, in `.agents/skills/` (edit there, then run
`tools/sync-agent-skills.sh` to mirror them to `.claude/skills/` and `.android-studio/skills/`):

| Skill | Use for |
| --- | --- |
| `velvet-design-system` | Any UI: Marquee tokens, type, shapes, art and shades, navigation, TV focus |
| `tv-focus-and-dpad` | Anything focusable on TV: focus order, restore, long-press, Back, key-event tests |
| `stremio-addon-protocol` | Add-on client, routing, stream parsing, AIOStreams Search API, auto-next |
| `velvet-verify` | Finishing any change: the verification loop and report |

Google's official Android skills (from `android/skills`) are installed globally on each machine,
not in the repo: run `tools/sync-agent-skills.sh --google` once per machine and to refresh them.
Never edit them. The list Velvet relies on is `tools/google-skills.txt`; if one is missing, say so
and follow `docs/ENGINEERING_STANDARDS.md` instead:

| Skill | Use for |
| --- | --- |
| `android-cli` | SDK, installing and running the app on devices, screenshots, docs lookup |
| `agp-9-upgrade` | Gradle and AGP 9 build setup |
| `navigation-3`, `navigation-event` | Navigation, back stack, scenes, back handling |
| `jetpack-compose-performance` | Any list, animation or focus effect; performance reviews |
| `leanback-to-compose-tv-migration` | Compose for TV patterns: focus, rows, hero, playback screen |
| `adaptive` | Phone and tablet layouts, window sizes |
| `edge-to-edge` | Phone insets and system bars |
| `testing-setup` | Test infrastructure (we use Roborazzi, see ADR 0007) |
| `anr-audit-and-fix`, `android-profiler`, `r8-analyzer` | Performance, ANRs, release size |
| `android-intent-security`, `android-permissions-security` | Manifest, intents, exported components |
