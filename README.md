# Velvet

A private, native player for Stremio add-ons on Fire TV, Android TV and Android phones. One APK,
a cinematic interface, and the best picture and sound the hardware can produce.

![Velvet on TV: the home screen with the continue-watching row](docs/images/tv-home.jpg)

> Personal use only. Velvet is a working name; the repo is private and builds are never
> distributed (see [License](#license)).

## Why

Stremio's add-on ecosystem is great; its interface isn't. The stream list is a wall of text, it
takes too many steps to start playing, it looks dated, and navigating it with a TV remote is clunky.

Velvet keeps the ecosystem and replaces everything you look at:

- **A stream picker you can read at a glance.** Quality tiers instead of a flat list,
  cached-or-not before you press anything, size and bitrate against your real connection, and
  what *your* TV and receiver will actually do with each release.
- **Fewer steps.** OK resumes; hold OK for details. Next episodes auto-play with the same release.
- **Made for the remote.** A top bar instead of a sidebar, focus shown as scale and light rather
  than borders, rows that remember where you were.
- **No Stremio account.** Velvet speaks the add-on protocol itself; AIOStreams is the main source.

![Velvet's stream picker: quality tiers, sources, and what this TV will do with each release](docs/images/tv-streams.jpg)

## Picture and sound

| Capability | How |
| --- | --- |
| Dolby Vision 5 / 8.1 | Hardware decoding through Media3; profile 8.1 falls back to HDR10 on non-DV screens |
| Dolby Vision 7 (UHD Blu-ray remux) | RPU converted to 8.1 while playing (libdovi) |
| HDR10, HDR10+, HLG | Passed through to the display |
| Atmos (TrueHD, DD+ JOC), DTS-HD | Bitstream passthrough to the receiver; FFmpeg decode where the device can't |
| Frame rate | Display switches to the content's rate (23.976 / 24 / 25 / 50 / 59.94) and back |
| Subtitles | SRT, PGS, VobSub, WebVTT, fully styled ASS/SSA (libass) |
| Engines | ExoPlayer first, libmpv fallback, external player as a last resort |

Playback is Velvet's own engine on Google's Media3, with our own native modules around open-source
libraries (libdovi, libass, FFmpeg, libmpv) where Media3 stops.

## How it fits together

```
Fire TV / phone (Velvet)
  ├─ HTTPS over Tailscale ─► AIOStreams on the home server ─► Usenet, indexers, TorBox, torrent add-ons
  │                                                         └─ ISP-blocked lookups via ProtonVPN (gluetun)
  ├─ HTTPS ─► other Stremio add-ons (Cinemeta, OpenSubtitles, …)
  └─ HTTPS ─► TorBox / Easynews (video plays direct)
```

There is no server of our own. AIOStreams runs in Docker on a home server and does the merging,
filtering and sorting; Velvet is the client. Watch progress syncs through AIOStreams'
Jellyfin-compatible media server. The app itself is Kotlin and Jetpack Compose (Compose for TV on
the big screen), in modules with a strict layer order: screen → ViewModel → repository → data
source. Details in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

The code is held to one bar: highly performant, clean, scalable, modular, extendable and
maintainable for years. The build enforces it where it can (complexity limits, warnings as errors,
a module-graph check, Compose stability reports, benchmarks on the Fire TV); the rest is in the
[quality bar](docs/ENGINEERING_STANDARDS.md#quality-bar).

## Status

| Phase | What | State |
| --- | --- | --- |
| Design | Visual system and interactive TV + phone prototype | Done |
| Engineering setup | Architecture, standards, decision records, agent rules and skills | Done |
| 0 · Home stack | AIOStreams + ProtonVPN proxy + Tailscale on the home server; network block check | Config ready, to run at home |
| 1 · Benchmark | Use AIOStreams' own Android app for a week; build only if it falls short on interface or feel | Not started |
| 2 · App core | Compose UI (home, detail, search, library), add-on client, Velvet's Media3 player; gate: 4K Dolby Vision + Atmos plays on the Fire TV | Next |
| 3 · Everyday use | Stream picker from the Search API, same-release auto-next, watch sync, phone setup page, away mode; gate: a week of daily use | Planned |
| 4 · Polish | Final focus style and motion, fog glass fallbacks, profile 7, frame-rate and subtitle checks on the TV; gate: profile 7 plays as DV | Planned |

The full plan, with each phase's gate, is the
[Velvet Build Plan](https://claude.ai/artifact/XgoxstMsuCCPCbj2dNzFt6).

## Repository

```
AGENTS.md        rules for every coding agent (CLAUDE.md and GEMINI.md import it)
design/          DESIGN.md spec and the HTML prototype with its verification tools
docs/            ARCHITECTURE.md, ENGINEERING_STANDARDS.md, adr/ (decision records), images/
infra/           home server: Docker Compose, env examples, setup guide, netcheck.py
tools/           agent skill sync, the agent guard hook and its tests
.agents/skills/  Velvet's agent skills (mirrored to .claude/ and .android-studio/)
```

The Android project (`app/`, `feature/`, `core/`, `build-logic/`, `benchmark/`) arrives in phase 2;
its layout is already defined in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Getting started

**Prerequisites (macOS):** JDK 17, the Android SDK with command-line tools (the `android` CLI),
Python 3.8+, Google Chrome (prototype screenshots and checks) and Node.js (motion check).

**Once per machine**, install Google's Android skills globally so every coding agent can use them:

```sh
tools/sync-agent-skills.sh --google
```

**Prototype:** open `design/prototype/index.html` in a browser. Click the TV and drive it with the
arrow keys, Enter (hold for the second action) and Esc.

```sh
python3 -I design/prototype/tools/build.py   # rebuild after editing src.html
design/prototype/tools/verify.sh             # overlap, clipping and contrast for every focusable
node design/prototype/tools/motion.mjs lens  # frame-by-frame motion check (lens | light | depth)
```

**Home server:** follow [infra/README.md](infra/README.md). Run `python3 infra/netcheck.py` on the
server first to see which hosts your ISP blocks.

**App (from phase 2):**

```sh
./gradlew spotlessApply check     # format, lint, detekt, unit and screenshot tests
./gradlew :app:installDebug       # install on a connected TV or phone
```

## Working with coding agents

Most code is written with AI coding agents, so the rules are written down for them:

- [AGENTS.md](AGENTS.md) is the single rulebook: rules that are never broken, what needs the
  owner's approval, the working loop, and which skill to load for which task.
- Skills: four Velvet skills in `.agents/skills/` (design system, TV focus, add-on protocol,
  verification) plus Google's official Android skills installed globally.
- Guardrails for Claude Code (`.claude/settings.json`, `tools/agent-guard.py`): no edits to
  vendored code or Google's skills, no access to secret files, and commits and pushes always ask.
- Every change ends with the [verification loop](.agents/skills/velvet-verify/SKILL.md): what
  changed, how it was verified, and what wasn't.

## Docs

| Document | What's in it |
| --- | --- |
| [design/DESIGN.md](design/DESIGN.md) | Visual system, focus styles, motion, picture and sound, feedback log |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Layers, modules, navigation, data flows, cross-cutting decisions |
| [docs/ENGINEERING_STANDARDS.md](docs/ENGINEERING_STANDARDS.md) | Kotlin, Compose and TV rules, testing, performance budgets, definition of done |
| [docs/adr/](docs/adr/README.md) | Decision records: why things are the way they are |
| [infra/README.md](infra/README.md) | Home server setup: Ubuntu, Docker, AIOStreams, ProtonVPN, Tailscale |

## License

Private, for personal use only; not licensed for redistribution.

- Velvet's code is its own. Native libraries added for playback keep their licenses (libdovi MIT,
  libass ISC, FFmpeg and libmpv as LGPL builds).
- [Phosphor icons](https://phosphoricons.com) (MIT) and [Figtree](https://github.com/google/fonts/tree/main/ofl/figtree) and [DM Mono](https://github.com/google/fonts/tree/main/ofl/dmmono)
  (SIL OFL 1.1).
- Titles and artwork in the prototype and these screenshots come from Cinemeta and are used only as
  private design reference.
