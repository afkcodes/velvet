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
- **Starts at once, keeps playing.** Play starts in about a second, the next episode in a quarter
  of one, and a slow connection gets a release it can carry instead of a spinner.
- **Never worse than the file.** Velvet never lowers the picture or the sound it was given: no
  clipping, no needless rounding, no downscaling ([AGENTS.md](AGENTS.md) rule 11). Every sound and
  picture step is measured on a real device.
- **For the remote, next.** A top bar, focus shown as scale and light, rows that remember where you
  were. The TV layouts exist in code and are not tested on a TV yet.

## Features

Playback is Velvet's own engine on Google's Media3, with FFmpeg (sound) and libdovi (Dolby Vision 7)
built from source where Media3 stops. "Checked" means seen or measured on a real phone (the POCO F4 unless the row says the Moto);
"Done" means built and covered by tests, in use but not measured on its own; "Needs the TV" or
"Needs the Moto" means built and tested in code, waiting for the Fire TV or a phone with its own
Dolby decoder (both from 2026-12-04). Every feature, with how it is built and its phase, is in
[docs/specs/player.md](docs/specs/player.md).

### Picture

| Feature | State |
| --- | --- |
| Dolby Vision 5 and 8.1 in hardware; 8.1 falls back to HDR10 on screens without Dolby Vision | Checked on the Moto (8.1); Done (5, and the fallback) |
| Dolby Vision 7 (UHD Blu-ray remux) converted to 8.1 while it plays (libdovi) where the decoder takes profile 8, as the POCO's does; elsewhere its HEVC base layer plays as HDR10. The stats say which | Checked on a UHD remux (0 frames failed) |
| HDR10, HDR10+ and HLG passed to the display | Done |
| Fit that fills without cropping: a film stored with black bars in its frame (2.39:1 at 16:9) is fitted by its picture, so the bars go past the screen's edge and the picture never does | Checked |
| Play picks a release this device plays as made: codecs, heights and Dolby Vision profiles the hardware lacks go behind those it plays | Checked |
| Frame-rate matching on TV (23.976, 24, 25, 50, 59.94 and 60, or a multiple), and 4K films switch a TV set to 1080p up to 2160p in the same step; the resolution never goes down | Needs the TV |
| Containers and links: MKV, MP4, TS, WebM, AVI and the rest; HLS and DASH; ClearKey-protected streams decrypted on the device | Done |
| A video that never shows a picture ends in "Can't play this release" with Choose another, never a black screen | Done |

### Sound

| Feature | State |
| --- | --- |
| Full precision from the decoder to the speaker: every decoder gives float, 24-bit sound keeps its 24 bits, and a lossy decoder's overshoot is limited to −1 dBFS instead of clipped. With nothing switched on, every sample arrives as the decoder made it | Checked (Dolby Digital overshoot: flat factor 22.4 → 0.02, same loudness); Done (24-bit, which a 16-bit recording can't show) |
| Dolby Digital, Dolby Digital Plus, TrueHD and DTS decoded by FFmpeg where the device can't (every phone without a Dolby decoder); Atmos and DTS:X play their bed | Checked (Dolby Digital; TrueHD on the Moto); Done (DTS) |
| Velvet's own mix to stereo for phone speakers and headphones (ITU Lo/Ro, no clipping, as loud as Android's own) | Checked (75 clipped samples in 90 s → 0) |
| Steps aside for what can use more channels: Atmos on a phone's own Dolby decoder, the system's spatializer on headphones, a receiver or a multichannel headset | Needs the Moto (Atmos) and the TV (receiver) |
| 7.1 folded into 5.1 by Velvet for a 5.1 receiver, through the same limiter | Needs the TV |
| 5.1 and 7.1 keep their direct route to the receiver: the output opens in the most precise format the HDMI takes as it is, dithered when it must be shortened | Needs the TV |
| Bitstream passthrough to a receiver: Dolby Digital (Plus, Atmos), TrueHD, DTS, DTS-HD, DTS:X | Needs the TV |
| Night mode ("Evens out loud scenes") and dialogue boost ("Voices clearer over music and effects"), switched on and off mid-film without a click | Checked (loudness range halved; dialogue +3 dB) |
| Speed from 0.5× to 2× with lip sync held | Checked at 0.5× and 1.25× (within 15 ms of normal speed); Done (the rest) |
| Audio delay in 10 ms steps; the audio language you pick is remembered for the whole show | Done |
| Never silent without saying so: a track that can't play here says "No sound" and offers another release | Done |

### Subtitles

| Feature | State |
| --- | --- |
| SRT, WebVTT, TTML, PGS, VobSub and basic ASS/SSA from the file; add-on subtitles (OpenSubtitles and others) merged by language | Done |
| Style: size, colour, edge and height, with a live preview | Done |
| Your pick (or Off) remembered for the whole show; forced subtitles shown when they translate what you hear; a delay | Done |
| Fully styled ASS/SSA (libass) and two languages at once | Planned |

### Starting and streaming

| Feature | State |
| --- | --- |
| Instant start: the title page gets Play's release ready while you look at it, so Play reaches the first frame in about a second; a debrid link's redirect is remembered | Checked (6.97 s → 0.85 s) |
| Instant next episode: the next episode is found and readied before the credits | Checked (6.68 s → 0.24 s) |
| Fits the connection: Velvet learns the speed each network sustains and ranks what it can carry; Sources says "May stall" on a release that needs more | Done |
| A storage buffer of 1, 2 or 4 GB that reads up to 20 minutes ahead | Checked |
| Parallel downloading over up to 4 connections where a server caps each one, learned per host | Checked |
| Steps down before a stall: a lighter release of the same video at the same second, automatically or when you say | Checked |
| An expired debrid link is fetched again and the film continues at the same second | Checked |
| A link that never answers is given up after 8 s, and Play moves to the next release that starts | Done |

### The player

| Feature | State |
| --- | --- |
| Every menu on frosted glass over the film: a panel at the right in landscape, a sheet from the bottom upright; the controls step away while it is open | Checked (0.45 % slow frames while scrolling it over a film) |
| Chapters on the seek bar, their names while you scrub, and a list to jump between them | Checked |
| Skip intro and recap, from the file's chapters or from TheIntroDB for files without | Checked |
| Up next with the same release, and "Still watching?" | Checked (up next); Done ("Still watching?") |
| Picture-in-picture, double-tap seek, swipes for brightness and volume, lock, sleep timer | Checked (picture-in-picture); Done (the rest) |
| Stats for nerds: codec, HDR and Dolby Vision, the sound's way out, decoder, bitrates, network, buffer and the start's own timeline | Checked |
| TalkBack: the seek bar says where you are ("18:10 of 49:16") without chattering every second | Done |
| A libmpv fallback for files Media3 can't play, an external-player hand-off, seek thumbnails | Planned |

### The app

| Feature | State |
| --- | --- |
| Home (a hero, rows, Continue Watching), See all, Search and Library (Continue Watching, My List) | Checked |
| Title page with seasons and episodes, and a release you can choose for any single episode | Checked |
| Cast with photos on the title page, a page for each person with their films and shows, and the cast in the player's More; from TMDB, with your own free token | Done |
| Sources: releases grouped by quality with badges (Dolby Vision, HDR, Atmos), size, file name and whether each is ready to play | Checked |
| Settings, every choice on a sheet | Checked |
| Setup on first run: paste an add-on link (masked, kept encrypted on the phone) or restore a backup | Checked |
| An encrypted `.velvet` backup of every setting and choice, restored on a new phone | Done |
| Privacy: add-on links and keys encrypted, debrid links and Tailscale hosts never logged or shown | Done |
| TV layouts: a top bar, D-pad focus, side panels in the player | Needs the TV |
| Watch progress synced through AIOStreams' Jellyfin-compatible server; setting up the TV from the phone | Planned |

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

As of 2026-11-29 the whole phone app runs on the owner's phone as a signed release, with every
feature above but those that need the TV or the Moto, or are planned. The order is phone first, then TV: from 2026-12-04 the Fire TV (TV layouts,
passthrough, frame-rate and 4K switching, multichannel to the receiver) and a Motorola phone with
its own Dolby Vision and Atmos decoders.

| Phase | What | State |
| --- | --- | --- |
| Engineering setup | Architecture, standards, decision records, agent rules and skills | Done |
| 0 · Home stack | AIOStreams + ProtonVPN proxy + Tailscale on the home server; network block check | In progress: configured, not yet run at home |
| 1 · Benchmark | Use AIOStreams' own Android app for a week before building | Skipped in practice: the app was built without it (git history shows no trace of it) |
| 2 · App core | Add-on client, Cinemeta, Compose UI, Velvet's Media3 player; gate: 4K Dolby Vision + Atmos plays on the Fire TV | In progress: done on the phone, TV layouts written and not yet tested on a TV |
| 3 · Everyday use | Source picker, same-release auto-next, phone setup, backup and signing, the slow-network pack, instant start, sound, chapters, then watch sync and away mode | In progress: all of it done on the phone but watch sync and away mode |
| 4 · Polish | Final motion, passthrough and frame-rate checks on a TV, libass, libmpv | Planned; Dolby Vision 7 to 8.1 moved earlier and is done |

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
- [Hanji's icons](https://github.com/afkcodes/hanji-web/tree/main/packages/icons), reshaped from
  [Solar](https://www.figma.com/community/file/1166831539721848736) by 480 Design (CC BY 4.0), drawn from path data
  generated by [tools/generate-hanji-icons.py](tools/generate-hanji-icons.py).
- [Figtree](https://github.com/google/fonts/tree/main/ofl/figtree) and [DM Mono](https://github.com/google/fonts/tree/main/ofl/dmmono)
  (SIL OFL 1.1).
- [libdovi](https://github.com/quietvoid/dovi_tool) 3.4.0 (MIT), dovi_tool's `dolby_vision` crate, converts Dolby
  Vision profile 7 to 8.1 through Velvet's own JNI bridge, with the Rust crates it is built with (MIT, or MIT or
  Apache-2.0, such as `jni`); built from pinned sources by
  [third_party/libdovi/build.sh](third_party/libdovi/README.md). Dolby Vision is a trademark of Dolby Laboratories.
- Planned, not in the build yet: libass (ISC) and libmpv (LGPL build); they will keep their licenses.
- Titles and artwork in the screenshots come from Cinemeta and are used only as private design
  reference.
