# Velvet

A private, native player for Stremio add-ons on Android phones, Android TV and Fire TV. One APK, a
cinematic interface, and the best picture and sound the hardware can produce. The phone app is built
and in daily use; the TV layouts come next.

<p align="center">
  <img src="docs/images/phone-home.jpg" width="190" alt="Home: a hero for the top title with its logo, quality badges and a Play button, then the Continue Watching row and the floating tab bar">
  <img src="docs/images/phone-title.jpg" width="190" alt="Title page for a series: hero, Resume button with progress, synopsis, cast, and the episode list with a season switch">
  <img src="docs/images/phone-sources.jpg" width="190" alt="Sources sheet over a film's page: releases grouped by quality, the one Play picks marked, each with its badges, size, file name and whether it is ready to play">
</p>
<p align="center">
  <img src="docs/images/phone-search.jpg" width="190" alt="Search: a search field, recent searches and a Browse grid of genre tiles">
  <img src="docs/images/phone-library.jpg" width="190" alt="Library: Continue Watching and My List with a filter for all, movies or series">
  <img src="docs/images/phone-setup.jpg" width="190" alt="First-run Setup over a wall of posters: paste an add-on link, with the link masked and a note that it stays on the phone, encrypted">
</p>
<p align="center">
  <img src="docs/images/player-controls.jpg" width="640" alt="The player in landscape: title and episode at the top, rewind, pause and forward in the middle, a scrub bar, and a bar of Episodes, Subtitles, Audio, Speed, Fit and Next">
</p>
<p align="center">
  <img src="docs/images/player-start.jpg" width="640" alt="The player's start screen: the title's logo over blurred art, a progress ring, the episode and the release's badges and source">
</p>

The pictures are the approved mockups of the current design ([ADR 0015](docs/adr/0015-uta-sibling-design.md),
Uta's video sibling), which the phone app is built to; titles and artwork come from Cinemeta.

> Personal use only. Velvet is a working name; the repo is private and builds are never
> distributed (see [License](#license)).

## Why

Stremio's add-on ecosystem is great; its interface isn't. The stream list is a wall of text, it
takes too many steps to start playing, and it looks dated.

Velvet keeps the ecosystem and replaces everything you look at:

- **A source list you can read at a glance.** Releases grouped by quality, badges for Dolby Vision,
  HDR and Atmos, size, and whether a release is ready to play before you press anything.
- **Fewer steps.** Play picks the best release by itself; Sources lets you choose, for a film or
  for any single episode. Resume picks up where you stopped, and the next episode follows with the
  same release.
- **No Stremio account.** Velvet speaks the add-on protocol itself; any add-on link works, and
  AIOStreams is the main source.
- **For the remote, next.** A top bar, focus shown as scale and light, rows that remember where you
  were. The TV layouts exist in code and are not tested on a TV yet.

## Picture and sound

| Capability | State |
| --- | --- |
| Dolby Vision 5 and 8.1 | Done: hardware decoding through Media3; 8.1 falls back to HDR10 on screens without Dolby Vision |
| Dolby Vision 7 (UHD Blu-ray remux) | Written, not yet checked on the phone: converted to 8.1 while it plays (libdovi) where the decoder takes profile 8, as on the POCO; elsewhere its HEVC base layer plays as HDR10 |
| HDR10, HDR10+, HLG | Passed to the display |
| AC-3, E-AC-3, TrueHD, DTS (Atmos beds included) | Done: decoded to multichannel sound with FFmpeg, because phones have no Dolby or DTS decoders |
| Bitstream passthrough to a receiver | Written, not yet checked on a receiver |
| Frame-rate matching | Written, not yet checked on a TV |
| Streams | MKV, MP4, TS and the rest through Media3, and HLS links |
| Subtitles | SRT, WebVTT, PGS and VobSub, add-on subtitles merged by language, and a style setting (size, colour, edge, height); fully styled ASS/SSA (libass) is planned |
| Player | Picture-in-picture, gestures, speed, fit, sleep timer, audio and subtitle delay, up next, skip intro and recap (from chapters, and from TheIntroDB for files without), a stats overlay, and a watchdog that turns a video that never shows a picture into an error |
| Engines | Media3 only. A libmpv fallback and an external-player hand-off are planned |

Playback is Velvet's own engine on Google's Media3, with the FFmpeg audio decoder built from source
where Media3 stops. The full list, with each feature's phase, is [docs/specs/player.md](docs/specs/player.md).

## How it fits together

```
Fire TV / phone (Velvet)
  ├─ HTTPS over Tailscale ─► AIOStreams on the home server ─► Usenet, indexers, TorBox, torrent add-ons
  │                                                         └─ ISP-blocked lookups via ProtonVPN (gluetun)
  ├─ HTTPS ─► other Stremio add-ons (Cinemeta, OpenSubtitles, …)
  └─ HTTPS ─► TorBox / Easynews (video plays direct)
```

There is no server of our own. AIOStreams runs in Docker on a home server and does the merging,
filtering and sorting; Velvet is the client. Watch progress is kept on the phone today; syncing it
through AIOStreams' Jellyfin-compatible media server is planned. The app itself is Kotlin and Jetpack Compose (Compose for TV on
the big screen), in modules with a strict layer order: screen → ViewModel → repository → data
source. Details in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

The code is held to one bar: highly performant, clean, scalable, modular, extendable and
maintainable for years. The build enforces it where it can (complexity limits, warnings as errors,
a module-graph check, Compose stability reports, benchmarks on the Fire TV); the rest is in the
[quality bar](docs/ENGINEERING_STANDARDS.md#quality-bar).

## Status

As of 2026-11-25 the whole phone app runs on the owner's phone as a signed release: Home (hero, rows,
Continue Watching), See all, the title page (seasons, episodes, a release per episode), the Sources
sheet, Search, Library, Settings, first-run Setup (add-on links, restore from a backup, a poster
wall), the flight of a card's picture into its title page, and the player. Settings are encrypted,
and an encrypted `.velvet` backup restores them on a new phone. The order is phone first, then TV.

| Phase | What | State |
| --- | --- | --- |
| Engineering setup | Architecture, standards, decision records, agent rules and skills | Done |
| 0 · Home stack | AIOStreams + ProtonVPN proxy + Tailscale on the home server; network block check | In progress: configured, not yet run at home |
| 1 · Benchmark | Use AIOStreams' own Android app for a week before building | Skipped in practice: the app was built without it (git history shows no trace of it) |
| 2 · App core | Add-on client, Cinemeta, Compose UI, Velvet's Media3 player; gate: 4K Dolby Vision + Atmos plays on the Fire TV | In progress: done on the phone, TV layouts written and not yet tested on a TV |
| 3 · Everyday use | Source picker, same-release auto-next, phone setup, backup and release signing, then watch sync and away mode | In progress: picker, auto-next, setup, backup and signing done; watch sync not started |
| 4 · Polish | Final motion, passthrough and frame-rate checks on a TV, profile 7 to 8.1, libass, libmpv | Planned; profile 7 plays its base layer as HDR10 meanwhile |

The full plan, with each phase's gate, is the
[Velvet Build Plan](https://claude.ai/artifact/XgoxstMsuCCPCbj2dNzFt6).

## Repository

```
AGENTS.md        rules for every coding agent (CLAUDE.md and GEMINI.md import it)
app/             entry point, Hilt root, the TV/phone switch, navigation hosts
feature/         one module per screen family: setup, home, detail, player, search, library, settings
core/            model, common, network, addons, database, datastore, data, playback, designsystem,
                 ui, navigation, testing
benchmark/       macrobenchmarks and the baseline profile
build-logic/     convention plugins; versions only in gradle/libs.versions.toml
config/          detekt and Compose stability rules
docs/            ARCHITECTURE.md, ENGINEERING_STANDARDS.md, release.md, adr/, specs/, images/
infra/           home server: Docker Compose, env examples, setup guide, netcheck.py
tools/           agent skill sync, the agent guard hook, the profile measuring script
third_party/     native libraries built from pinned sources by script (ffmpeg/: Media3's FFmpeg audio decoder)
.agents/skills/  Velvet's agent skills (mirrored to .claude/ and .android-studio/)
```

The layers and modules are described in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Getting started

**Prerequisites (macOS):** JDK 17, the Android SDK with command-line tools (the `android` CLI),
and Python 3.8+.

**Once per machine**, install Google's Android skills globally so every coding agent can use them:

```sh
tools/sync-agent-skills.sh --google
```

**Home server:** follow [infra/README.md](infra/README.md). Run `python3 infra/netcheck.py` on the
server first to see which hosts your ISP blocks.

**App:**

```sh
./gradlew spotlessApply check        # format, lint, detekt, unit and screenshot tests
./gradlew :app:assembleDebug         # debug build
./gradlew :app:assembleProfile       # release-like build for measuring, its own package
./gradlew :app:assembleRelease       # release build, signed with your own key
```

Test on real devices, not emulators: a phone over wireless adb, a Fire TV over `adb connect`.

- **Debug** installs with `./gradlew :app:installDebug`. It is signed with the debug key, so it can't
  be installed over a release build of the same app.
- **Profile** installs beside the release as `codes.afk.velvet.profile`, so use it on a phone that
  runs the release: `adb install -r app/build/outputs/apk/profile/app-profile.apk`.
  `tools/profile-measure.sh` builds it and measures frame times on a phone.
- **Release** needs your own signing key, kept outside the repository. Without it the build makes
  an unsigned APK and says so. How to make the key and move a phone to the release:
  [docs/release.md](docs/release.md).

## Working with coding agents

Most code is written with AI coding agents, so the rules are written down for them:

- [AGENTS.md](AGENTS.md) is the single rulebook: rules that are never broken, what needs the
  owner's approval, the working loop, and which skill to load for which task.
- Skills: four Velvet skills in `.agents/skills/` (design system, TV focus, add-on protocol,
  verification) plus Google's official Android skills installed globally.
- Guardrails for Claude Code (`.claude/settings.json`, `tools/agent-guard.py`): no edits to
  vendored code or Google's skills, no access to secret files, and force-pushes ask first. Verified work is committed and pushed
  without asking, and delegated work lands on `main` through a reviewed pull request.
- Every change ends with the [verification loop](.agents/skills/velvet-verify/SKILL.md): what
  changed, how it was verified, and what wasn't.

## Docs

| Document | What's in it |
| --- | --- |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Layers, modules, navigation, data flows, cross-cutting decisions |
| [docs/ENGINEERING_STANDARDS.md](docs/ENGINEERING_STANDARDS.md) | Kotlin, Compose and TV rules, testing, performance budgets, definition of done |
| [docs/adr/](docs/adr/README.md) | Index of the decision records: why things are the way they are |
| [docs/specs/player.md](docs/specs/player.md) | Every player feature, how it is built and its phase |
| [docs/release.md](docs/release.md) | Signing the release and moving a phone to it |
| [infra/README.md](infra/README.md) | Home server setup: Ubuntu, Docker, AIOStreams, ProtonVPN, Tailscale |

## License

Private, for personal use only; not licensed for redistribution.

- Velvet's code is its own. The Android libraries in the build (Jetpack Compose, Media3, Hilt, Room,
  Coil, OkHttp, Tink and kotlinx) are Apache-2.0, taken through the version catalog.
- [FFmpeg](https://ffmpeg.org) 6.1.6 (LGPL-2.1-or-later) decodes AC-3, E-AC-3, TrueHD and DTS sound through
  [Media3's FFmpeg decoder](https://github.com/androidx/media/tree/release/libraries/decoder_ffmpeg) (Apache-2.0);
  built unmodified from source by [third_party/ffmpeg/build.sh](third_party/ffmpeg/README.md). FFmpeg is a trademark
  of Fabrice Bellard.
- [Remix Icon](https://remixicon.com) (Apache-2.0) and [Figtree](https://github.com/google/fonts/tree/main/ofl/figtree) and [DM Mono](https://github.com/google/fonts/tree/main/ofl/dmmono)
  (SIL OFL 1.1).
- [libdovi](https://github.com/quietvoid/dovi_tool) 3.4.0 (MIT), dovi_tool's `dolby_vision` crate, converts Dolby
  Vision profile 7 to 8.1 through Velvet's own JNI bridge, with the Rust crates it is built with (MIT, or MIT or
  Apache-2.0, such as `jni`); built from pinned sources by
  [third_party/libdovi/build.sh](third_party/libdovi/README.md). Dolby Vision is a trademark of Dolby Laboratories.
- Planned, not in the build yet: libass (ISC) and libmpv (LGPL build); they will keep their licenses.
- Titles and artwork in the screenshots come from Cinemeta and are used only as private design
  reference.
