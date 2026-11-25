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
  by script, never edited by hand. FFmpeg audio decoding was moved to now (amended 2026-11-23; see
  below).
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

## Amendment (2026-11-23): FFmpeg audio decoding now, not in phase 4

### Context
On the POCO F4, where the owner tests first, a video played with no sound. The phone's decoders
(`/vendor/etc/media_codecs*.xml` and the software codec APEX) are AAC, MP3, FLAC, Opus, Vorbis, AMR
and G.711; its Dolby configuration has only Dolby Vision video decoders. It has no AC-3, E-AC-3,
TrueHD or DTS decoder and no receiver to pass them to, so Media3 found no renderer for those tracks
and played the picture alone. Most of the owner's releases are DD+, TrueHD or DTS: phones were
silent for nearly everything, which can't wait for phase 4.

### Decision
- Media3's FFmpeg audio decoder (`libraries/decoder_ffmpeg`) is built from source now by
  `third_party/ffmpeg/build.sh`: Media3's module at the tag of the app's Media3 (1.11.1) and FFmpeg
  6.1.6, both checked against pinned SHA-256s; an LGPL-2.1-or-later build with no external
  libraries and only the ac3, eac3, truehd, mlp and dca decoders; NDK r29 at API 28, for
  `armeabi-v7a` and `arm64-v8a`. Nothing upstream is patched. FFmpeg 6.1 rather than the 6.0 that
  Media3's README names: the same API generation (libavcodec 60), and still maintained.
- The script publishes an AAR to `third_party/ffmpeg/maven`, which is committed; the app's build
  reads it through an `exclusiveContent` repository, so `./gradlew check` needs no NDK. Its catalog
  entry takes Media3's version, so a Media3 update fails to resolve until the script is rerun.
- `:core:playback` runs the renderers factory in `EXTENSION_RENDERER_MODE_ON`: the device's decoders
  and passthrough come first, and FFmpeg takes only what they can't. A TV with a receiver still
  sends Atmos and DTS to it untouched. FFmpeg writes to the same delayed sink, so the audio delay
  holds.
- Sound is never missing without a word: when no audio track can play (a format FFmpeg isn't built
  for, such as Dolby AC-4 or DTS:X profile 2), `PlayerState.unplayableAudio` names it, the player says
  "No sound: this release's audio (DTS:X) can't play here." with "Choose another", and the stats
  show the audio's way out ("E-AC-3 5.1 → FFmpeg → stereo" on a phone's speakers).

### Consequences
- The APK grows by about 2.18 MB with both ABIs (the libraries are stored uncompressed, about 1.1 MB
  each; one APK per ABI would carry one).
- FFmpeg's licence text and notice ship in the app's `assets/licenses` and Settings lists FFmpeg.
  LGPL holds because the source, the script and the configuration are in the repository and the
  library can be rebuilt and replaced.
- libdovi, libass, libmpv and software AV1 stay in phase 4, each with its own ADR.

## Amendment (2026-11-25): libdovi now, not in phase 4

### Context
The owner's films are mostly UHD Blu-ray remuxes: Dolby Vision profile 7, which in MKV is one HEVC track holding the
base layer, the enhancement layer (UNSPEC63 NAL units) and an RPU per frame (UNSPEC62). The POCO F4's Dolby Vision
decoder (`c2.dolby.decoder.hevc`) takes profiles 4, 5, 8 and 9 and not 7, so since #51 these films play their HDR10
base layer: no Dolby Vision at all on the phone the owner tests on first. The owner approved bringing libdovi forward.

### Decision
- Profile 7 is converted to profile 8.1 while it plays, as other players do: each frame's RPU through dovi_tool's
  `dolby_vision` crate (libdovi) in mode 2, the enhancement layer left out, and the decoder told the stream is profile
  8. It happens between Media3's extractors and the sample queue (`Profile7TrackOutput` in `:core:playback`), only for
  a profile 7 track on a device where a Dolby Vision decoder takes profile 8 at the stream's level and the screen shows
  Dolby Vision; one decision function (`DolbyVisionFallback.route`, route `CONVERT_TO_8_1`) says so for every stream.
  Everywhere else, and where the library doesn't load, profile 7 keeps playing its base layer.
- The native part is Velvet's own: a small Rust crate (`third_party/libdovi/bridge`) that calls the crate's Rust API
  through the `jni` crate and exports three methods (loaded, convert one RPU, version), catching every error and panic
  (`panic = "unwind"` so that it can). `third_party/libdovi/build.sh` pins the crate (3.4.0) and every dependency
  (`Cargo.lock`, `--locked --offline`, each archive checked against `sources.sha256`), runs the bridge's tests with
  dovi_tool's own RPU fixtures, builds for `armeabi-v7a` and `arm64-v8a` with NDK r29 at API 28 through cargo-ndk with
  Rust 1.99.1, checks exports, 16 KB alignment and that no build path is inside, and publishes an AAR to
  `third_party/libdovi/maven`, committed and read through `exclusiveContent` like FFmpeg's. An ordinary build needs no
  Rust and no NDK.
- The module graph keeps the AAR's group (`codes.afk.velvet.thirdparty`) to `:core:playback`, as it does Media3.

### Consequences
- The APK grows by about 0.47 MB on arm64 and 0.36 MB on 32-bit ARM (the libraries are stored uncompressed).
- Each converted frame costs one copy of its bytes and a start-code scan on the loading thread (about 90 µs for a 500 KB
  frame on the build machine's JVM) and one JNI call for its RPU (3 to 4 µs of conversion on the build machine).
- What can change mid-stream is one way only: after 24 RPUs fail in a row, or a sample can't be read, the track goes
  back to its base layer at the next key frame (a new decoder); it never goes from the base layer to Dolby Vision.
- libdovi is MIT and the Rust crates in it MIT or dual MIT and Apache-2.0; the notice ships in the app's
  `assets/licenses` and Settings lists it. libass, libmpv and software AV1 stay in phase 4, each with its own ADR.
