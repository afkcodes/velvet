# 0011 Velvet's own playback engine on Media3

Status: Accepted (2026-11-22). Supersedes [0004](0004-reuse-aiostreams-playback.md).

## Context
ADR 0004 planned to vendor AIOStreams' Android playback modules. The owner's principle is that
Velvet is the best implementation of everything and does not copy other apps. Libraries are fine;
another app's code is not.

Google's Media3 already covers most of what we need: hardware Dolby Vision (profiles 5 and 8.1) and
HDR10/HDR10+/HLG, bitstream passthrough of DD+ Atmos, TrueHD and DTS through `AudioCapabilities`,
tunneled playback, and MediaSession. The remaining gaps are known and each has a well-maintained
open-source library.

## Decision
- `:core:playback` is Velvet's own engine behind the `PlayerController` API: Media3 ExoPlayer,
  device capability detection (HDR, Dolby Vision, passthrough formats), frame-rate matching,
  MediaSession and Media3's Compose `PlayerSurface`.
- Where Media3 stops, Velvet adds its own native modules around libraries, each with its own ADR
  when started (phase 4): Dolby Vision profile 7 to 8.1 conversion (libdovi), styled ASS/SSA
  subtitles (libass), FFmpeg audio decoding (Media3's FFmpeg decoder, built from source) and a
  libmpv fallback engine. Native library sources, if vendored, live in `third_party/` and are built
  by script, never edited by hand.
- Other apps (AIOStreams' Android app, Kodi, Just Player, mpv-android) may be read to learn from;
  their code is not copied.
- The toolchain is no longer tied to anyone else's project: latest stable Gradle (9.9.2), AGP
  (9.5.2), Kotlin (2.4.21), compileSdk and targetSdk 37, minSdk 28 (Fire OS 7). The NDK is added
  with the first native module.

## Consequences
- No AGPL code in the app; each native library's license is checked when it is added (libdovi MIT,
  libass ISC, FFmpeg and libmpv as LGPL builds).
- The phase 2 gate is unchanged: 4K Dolby Vision (profile 5 or 8.1) with Atmos passthrough on the
  Fire TV through Media3. Profile 7 conversion, libass and mpv stay in phase 4 and are our work.
- The module-graph check (ADR 0010) enforces that only `:core:playback` depends on Media3 and the
  native player modules.
- AIOStreams the server (ADR 0002) is unaffected; it remains the backend.
