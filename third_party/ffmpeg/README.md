# FFmpeg audio decoder

Media3's FFmpeg audio decoder (`libraries/decoder_ffmpeg`), built from source for Velvet (ADR 0011, amended
2026-11-23). It decodes AC-3, E-AC-3 (Dolby Digital Plus, with Atmos as its 5.1 or 7.1 bed), Dolby TrueHD and DTS
(including DTS-HD) on devices that can neither decode them nor pass them to a receiver. Phones are such devices: the
POCO F4 has AAC, MP3, FLAC, Opus, Vorbis, AMR and G.711 decoders and nothing from Dolby or DTS, so without this most
releases played silent.

The player tries the device first: its own decoders, and on a TV the receiver through passthrough. FFmpeg only takes
what they can't (`ExoPlayers.renderersFactory` in `:core:playback`, `EXTENSION_RENDERER_MODE_ON`).

## What is here

| Path | What |
| --- | --- |
| `build.sh` | Downloads, checks, builds and publishes everything below; the only way anything in `maven/` changes |
| `sources.sha256` | SHA-256 of every downloaded source file; `build.sh` refuses a download that doesn't match |
| `aar/` | A Gradle build of its own that packages Media3's module (its sources, unchanged) as an AAR; run only by `build.sh` |
| `maven/` | The built AAR, as a Maven repository the app's build reads (`settings.gradle.kts`, `exclusiveContent`) |
| `target/` | Work files (downloads, FFmpeg's tree, Gradle and CMake output); ignored by git |

An ordinary build (`./gradlew check`, `assembleDebug`) reads the committed AAR and needs no NDK.

## Versions

| Item | Version | Notes |
| --- | --- | --- |
| Media3 `decoder_ffmpeg` | 1.11.1 (tag `1.11.1` of `androidx/media`) | Must equal `androidx-media3` in `gradle/libs.versions.toml`; the script checks |
| FFmpeg | 6.1.6 (`ffmpeg-6.1.6.tar.xz` from ffmpeg.org, 2026-06-21) | Media3's README recommends 6.0. 6.1 is the same API generation (libavcodec 60, libavutil 58, libswresample 4) and is still maintained, while 6.0's last release was in 2023 |
| NDK | r29 (29.0.14206865) | Latest stable installed (ENGINEERING_STANDARDS: NDK latest stable); 16 KB pages by default |
| Android API level | 28 | Velvet's minSdk (Fire OS 7) |
| ABIs | `armeabi-v7a` (Fire TV sticks), `arm64-v8a` (phones) | |
| CMake | 3.22.1 (Android SDK) | Builds Media3's JNI wrapper with its own `CMakeLists.txt` |
| AGP | from the app's catalog | Packages the AAR |

## The build

FFmpeg is configured with the options of Media3's own `jni/build_ffmpeg.sh` at the same tag, for Velvet's two ABIs,
plus `--disable-autodetect` so that no external library is ever linked:

```
--target-os=android --enable-static --disable-shared --disable-doc --disable-programs --disable-everything
--disable-avdevice --disable-avformat --disable-swscale --disable-postproc --disable-avfilter --disable-symver
--enable-swresample --extra-ldexeflags=-pie --disable-v4l2-m2m --disable-vulkan --disable-autodetect
--enable-decoder=ac3 --enable-decoder=eac3 --enable-decoder=truehd --enable-decoder=mlp --enable-decoder=dca
```

- The decoders are those Media3's supported-formats table names for these formats (TrueHD needs `mlp` and `truehd`).
- It is an LGPL 2.1-or-later build: no `--enable-gpl`, no `--enable-nonfree`, no version 3. After each configure the
  script checks `CONFIG_GPL`, `CONFIG_NONFREE` and `CONFIG_VERSION3` are 0 and that every decoder above is enabled.
- The NDK's tools are found on `PATH` and FFmpeg is built in its own tree, so no path of the build machine ends up in
  the library.
- FFmpeg's headers and static libraries are installed into the module's `src/main/jni/ffmpeg`, where Media3's
  `CMakeLists.txt` looks. (The release tarball's own tree can't go there: its `VERSION` file stands in for libc++'s
  `<version>` header on macOS's case-insensitive disk.)
- Media3's sources, manifest, ProGuard rules and `CMakeLists.txt` are used as downloaded. Nothing upstream is patched.

## Outputs (build of 2026-11-23)

| File | Size | SHA-256 |
| --- | --- | --- |
| `maven/androidx/media3/lib-decoder-ffmpeg/1.11.1/lib-decoder-ffmpeg-1.11.1.aar` | 1,107,835 bytes | `a40425467c0611a8ca191a631241a6af6cd7ec485cddcefe2e37dd6ad1933248` |
| `jni/arm64-v8a/libffmpegJNI.so` in it | 1,092,912 bytes | `6db12bccaa0cd67695e3de0e4393e86382980e2d0cf194f96e0bb764d08630c8` |
| `jni/armeabi-v7a/libffmpegJNI.so` in it | 1,060,152 bytes | `d4958fc5657ba9e0ce9fdeb66ca37cfbb11af7c363f16603dc627afa5ea82f60` |

The libraries are stripped; arm64's is aligned for 16 KB pages. They link only `libc`, `libm`, `libdl`, `liblog` and
`libandroid`. In the APK they are stored uncompressed: FFmpeg adds about 2.18 MB with both ABIs (about 1.1 MB per
ABI), with its licence text and the decoder's classes.

The pinned source hashes are in `sources.sha256`. FFmpeg's tarball:
`d4fcb164028dd3beee5d92c0ac72e46aac6973c75ea12dc14de07bf8f407370a  ffmpeg-6.1.6.tar.xz` (pinned on first download from
ffmpeg.org over HTTPS; its PGP signature was not checked, as no gpg was at hand).

## Rebuilding

```sh
third_party/ffmpeg/build.sh            # JOBS=8 third_party/ffmpeg/build.sh to limit make's parallelism
```

Needs `curl`, `shasum`, `tar` with xz, `make`, NDK 29.0.14206865 and CMake 3.22.1 in the Android SDK
(`ANDROID_HOME`, else `~/Library/Android/sdk`). It takes a few minutes. Commit the changed files in `maven/` together
with any change to the pins, and update the outputs above.

Rebuild when:

- **Media3 is updated.** The catalog gives the AAR Media3's version, so the app's build fails to resolve
  `androidx.media3:lib-decoder-ffmpeg` until this is rebuilt. Set `MEDIA3_VERSION`, download the module's files at the
  new tag and replace their lines in `sources.sha256` (`shasum -a 256`), then run the script.
- **FFmpeg has a release with fixes** in the 6.1 series (or Media3 recommends a newer one). Set `FFMPEG_VERSION`,
  replace the tarball's line in `sources.sha256`, run, and update `core/playback/src/main/assets/licenses`.

## Licence

FFmpeg is LGPL-2.1-or-later; Media3's module (Java and the JNI wrapper) is Apache-2.0. The app ships FFmpeg's licence
text and a notice (`core/playback/src/main/assets/licenses/FFmpeg-LGPL-2.1.txt` and `FFmpeg-NOTICE.txt`, the text
taken from the tarball's `COPYING.LGPLv2.1`), and Settings lists FFmpeg among the open-source licences. This folder
holds everything needed to rebuild `libffmpegJNI.so` from a modified FFmpeg and replace it.

[FFmpeg](https://ffmpeg.org) is a trademark of Fabrice Bellard, originator of the FFmpeg project.
