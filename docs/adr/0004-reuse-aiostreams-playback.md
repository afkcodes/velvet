# 0004 Reuse AIOStreams' native playback modules

Status: Superseded by [0011](0011-own-playback-engine.md) (2026-11-22)

## Context
AIOStreams' Android app (AGPL-3.0, `packages/android`) is a WebView UI over native modules that
already do what we need: Media3 ExoPlayer with libass subtitles, libmpv fallback, libdovi profile 7
to 8.1 conversion, passthrough, frame-rate matching. Building this from scratch would take months.

## Decision
Vendor `playback`, `exoplayer`, `mpv`, `libs` and `natives` into `third_party/aiostreams-playback/`,
pinned to an upstream release and updated only by script. `:core:playback` wraps them behind our
`PlayerController` API; nothing else imports them. The WebView `app` and `bridge` modules are not
used; Velvet's Compose UI replaces them.

## Consequences
- The combined app is AGPL-3.0. It stays private; publishing a build or the source requires
  complying with AGPL-3.0.
- Toolchain (AGP, Kotlin, SDK levels, NDK) moves in step with the fork.
- Building `natives` needs rustup, the Android Rust targets and cargo-ndk.
