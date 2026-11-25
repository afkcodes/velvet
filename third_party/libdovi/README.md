# libdovi: Dolby Vision profile 7 to 8.1

Velvet's own JNI bridge to libdovi, the `dolby_vision` crate of [dovi_tool](https://github.com/quietvoid/dovi_tool),
built from pinned sources for Velvet (ADR 0011, amended 2026-11-25). It lets a UHD Blu-ray remux (Dolby Vision profile
7: an HEVC base layer, an enhancement layer and an RPU per frame) play as Dolby Vision on a device whose Dolby Vision
decoder takes profile 8 but not 7, such as the POCO F4 (`c2.dolby.decoder.hevc`).

`:core:playback` rewrites each frame on its way from the extractor to the decoder (`Profile7TrackOutput`): the
enhancement layer is left out, the RPU goes through this library to become profile 8.1, and the decoder is told the
stream is profile 8. Where the library can't load, or the device can't play profile 8 either, profile 7 plays its HDR10
base layer as before.

## What is here

| Path | What |
| --- | --- |
| `build.sh` | Fetches, checks, tests, builds and publishes everything below; the only way anything in `maven/` changes |
| `bridge/` | The bridge, a crate of Velvet's own (`velvet_dovi`): `Cargo.toml` and `Cargo.lock` pin every crate, `src/lib.rs` is the three native methods, `src/tests.rs` the tests that run on the build machine |
| `bridge/fixtures/` | Two profile 7 RPUs and one converted by dovi_tool, from dovi_tool's test assets (see "Licence") |
| `sources.sha256` | SHA-256 of every crate archive `Cargo.lock` pins; `build.sh` refuses a download that doesn't match, or a list that isn't exactly `Cargo.lock`'s |
| `aar/` | A Gradle build of its own that packages the libraries and `LibDovi.java`, their binding, as an AAR; run only by `build.sh` |
| `maven/` | The built AAR, as a Maven repository the app's build reads (`settings.gradle.kts`, `exclusiveContent`) |
| `target/` | Work files (its own Cargo home with the downloaded crates, Cargo's and Gradle's output); ignored by git |

An ordinary build (`./gradlew check`, `assembleDebug`) reads the committed AAR and needs no Rust and no NDK.

## Versions

| Item | Version | Notes |
| --- | --- | --- |
| `dolby_vision` crate (libdovi) | 3.4.0 (tag `libdovi-3.4.0` of dovi_tool) | Latest release; must equal `libdovi` in `gradle/libs.versions.toml` (the script checks) |
| `jni` crate | 0.22.4 | Latest release; the bridge's JNI binding |
| Rust | 1.99.1 | Latest stable; the script refuses another |
| cargo-ndk | 4.1.2 | Drives the NDK's linker for each ABI |
| NDK | r29 (29.0.14206865) | Latest stable installed; 16 KB pages by default |
| Android API level | 28 | Velvet's minSdk (Fire OS 7) |
| ABIs | `armeabi-v7a` (Fire TV sticks), `arm64-v8a` (phones) | |
| AGP | from the app's catalog | Packages the AAR |

Every crate is pinned exactly in `Cargo.lock` and built `--locked --offline` from the archives `sources.sha256` lists.
Compiled into the library, all MIT or dual MIT and Apache-2.0 (a choice of licences):

| Crate | Version | Licence |
| --- | --- | --- |
| dolby_vision | 3.4.0 | MIT |
| jni, jni-sys | 0.22.4, 0.4.1 | MIT or Apache-2.0 |
| anyhow | 1.0.105 | MIT or Apache-2.0 |
| bitvec, funty, radium, tap, wyz | 1.1.1, 2.0.0, 0.7.0, 1.0.1, 0.5.1 | MIT |
| bitvec_helpers, bitstream-io, no_std_io2 | 4.0.2, 4.10.0, 0.9.4 | MIT; MIT or Apache-2.0; Apache-2.0 or MIT |
| crc, crc-catalog | 3.4.0, 2.5.0 | MIT or Apache-2.0 |
| tinyvec | 1.13.3 | Zlib, Apache-2.0 or MIT |
| combine, bytes, memchr | 4.6.9, 1.12.2, 2.8.3 | MIT; MIT; Unlicense or MIT |
| cfg-if, log, thiserror, simd_cesu8, simdutf8 | 1.0.5, 0.4.35, 2.0.21, 1.2.0, 0.1.5 | MIT or Apache-2.0 |

The rest of `Cargo.lock` is used only while building (the `jni` and `thiserror` macros and their parsers) or only on
Windows.

## The bridge

`codes.afk.velvet.dovi.LibDovi` (in `aar/`) loads `libvelvet_dovi.so` the first time it is used and declares its three
native methods; the library exports exactly these and nothing else (the script checks):

| Method | What |
| --- | --- |
| `isLoaded()` | True once bound; `LibDovi.available()` is false where loading failed (an ABI with no library, such as an x86 emulator or the JVM running unit tests) |
| `convertRpu(nal, offset, length)` | One UNSPEC62 NAL unit, from its two-byte header on as it stands in the frame, parsed, converted with dovi_tool's mode 2 (`ConversionMode::To81`: profile 8.1, the dynamic metadata kept, the mapping made an identity) and written back with its header and emulation prevention bytes; null for anything that isn't a valid profile 7 or 8 RPU |
| `version()` | The `dolby_vision` crate's version, "3.4.0", for the stats overlay |

Nothing unwinds into the JVM: every method runs inside `catch_unwind` (the `jni` crate's `with_env`, and the conversion
once more on its own), errors and panics become null, and a Java exception a failed call left pending is cleared. That
is why the release profile keeps `panic = "unwind"`: with `"abort"`, a parser panic on one malformed frame would end the
app instead of dropping that frame's RPU.

The release profile is size-first: `opt-level = "s"`, fat LTO, one codegen unit, symbols stripped. `"s"` is a fifth
smaller than `3` and as fast on an RPU (3 to 4 µs each on the build machine); `"z"` is a little smaller again and 3 to
5 times slower. Source paths in the library (in the messages of the panics it catches) are remapped to `/cargo`,
`/rust` and `/velvet_dovi`, so no path of the build machine is in it (the script checks).

## Outputs (build of 2026-11-25)

| File | Size | SHA-256 |
| --- | --- | --- |
| `maven/codes/afk/velvet/thirdparty/libdovi/3.4.0/libdovi-3.4.0.aar` | 482,897 bytes | `ca004a50c7557fc8ceade18dff4bbd1decd35762e4a9612ba2d68891956dc4ae` |
| `jni/arm64-v8a/libvelvet_dovi.so` in it | 478,136 bytes | `cf52f233362d931cfb063c4fdc1cd11d838e53957663e2d9d1b06296e6999f0c` |
| `jni/armeabi-v7a/libvelvet_dovi.so` in it | 368,888 bytes | `7229c0e165b5108c63f7796a4580e7f2d17f8687427509b953cd9c84dd8ef65a` |

The build is reproducible: run again from an empty `target/` (a fresh download of every crate), it gives these same
bytes. The libraries link only `libc` and `libdl`. arm64's is aligned for 16 KB pages (every `LOAD` segment at `0x4000`; the
script checks). In the APK they are stored uncompressed: about 0.47 MB on a phone and 0.36 MB on a Fire TV stick.

## Tests

`build.sh` runs the bridge's tests on the build machine before it builds (`cargo test`; run them alone with
`cargo test --locked` in `bridge/`). With dovi_tool's own fixtures they check that a profile 7 MEL RPU becomes exactly
the profile 8.1 RPU dovi_tool makes of it, that a profile 7 FEL RPU becomes a valid profile 8.1 RPU (profile 8, no
enhancement layer mapping, the dynamic metadata kept), that converting twice changes nothing more, that every truncated
or corrupted RPU is refused without a panic, and that the reported version is the one `Cargo.lock` pins.

## Rebuilding

```sh
third_party/libdovi/build.sh
```

Needs Rust 1.99.1 with the `aarch64-linux-android` and `armv7-linux-androideabi` targets, cargo-ndk, `shasum`, and NDK
29.0.14206865 in the Android SDK (`ANDROID_HOME`, else `~/Library/Android/sdk`). It takes about two minutes. Commit the
changed files in `maven/` together with any change to the pins, and update the outputs above.

To move to a new release of the `dolby_vision` crate (or any other crate): change its version in `bridge/Cargo.toml`,
run `cargo update --manifest-path third_party/libdovi/bridge/Cargo.toml -p <crate> --precise <version>`, update
`DOLBY_VISION_VERSION` in `bridge/src/lib.rs`, `build.sh` and `libdovi` in the catalog, write the new `sources.sha256`
from `Cargo.lock` (each `checksum` with `<name>-<version>.crate`; the script says if they differ), review the crates'
changes, then run the script. A new Rust release is taken by changing `RUST_VERSION` in the script.

## Licence

The `dolby_vision` crate and dovi_tool are MIT (Copyright (c) 2026 quietvoid); the other crates are as listed above.
The app ships the notice in `core/playback/src/main/assets/licenses/libdovi-NOTICE.txt`, and Settings lists libdovi
among the open-source licences. The bridge (`bridge/`, `aar/`) is Velvet's own.

The files in `bridge/fixtures/` are dovi_tool's test assets `mel_orig.bin`, `fel_orig.bin` and `mel_to_81.bin`
(`assets/tests/` at the tag `libdovi-3.4.0`), copied unchanged under dovi_tool's MIT licence, which is beside them in
`LICENSE-dovi_tool`.

Dolby, Dolby Vision and the double-D symbol are trademarks of Dolby Laboratories.
