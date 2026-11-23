#!/usr/bin/env bash
# Rebuilds Media3's FFmpeg audio decoder for Velvet from pinned upstream sources (ADR 0011).
#
#   third_party/ffmpeg/build.sh
#
# 1. Downloads Media3's decoder_ffmpeg module at the tag of Velvet's Media3 and an FFmpeg release, and checks every file
#    against sources.sha256.
# 2. Builds FFmpeg with the pinned NDK for armeabi-v7a (Fire TV sticks) and arm64-v8a (phones): an LGPL build (no GPL,
#    no nonfree, no external libraries) with the audio decoders below and nothing else. The options are those of
#    Media3's own jni/build_ffmpeg.sh at the same tag, plus --disable-autodetect.
# 3. Builds Media3's JNI wrapper against it and publishes the AAR to third_party/ffmpeg/maven, where the app's build
#    finds it (settings.gradle.kts). An ordinary build never runs this script and needs no NDK.
#
# Nothing upstream is patched. Work files go to third_party/ffmpeg/target (ignored by git). Needs: curl, shasum, tar
# with xz, make, the NDK below and CMake 3.22.1 in the Android SDK (ANDROID_HOME, else ~/Library/Android/sdk). JOBS
# sets FFmpeg's make parallelism (default: every core).
set -euo pipefail

MEDIA3_VERSION="1.11.1" # Must equal androidx-media3 in gradle/libs.versions.toml (checked below).
FFMPEG_VERSION="6.1.6"
NDK_VERSION="29.0.14206865" # NDK r29
API_LEVEL="28"              # Velvet's minSdk (Fire OS 7).
ABIS=(armeabi-v7a arm64-v8a)
# Media3's supported-formats table: AC-3 ac3, E-AC-3 (and JOC) eac3, TrueHD mlp + truehd, DTS and DTS-HD dca.
DECODERS=(ac3 eac3 truehd mlp dca)

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
WORK="$HERE/target"
DOWNLOADS="$WORK/downloads"
MODULE="$WORK/decoder_ffmpeg"
FFMPEG_SOURCE="$WORK/ffmpeg-$FFMPEG_VERSION"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
NDK="$SDK/ndk/$NDK_VERSION"
JOBS="${JOBS:-$(sysctl -n hw.ncpu 2>/dev/null || nproc)}"

case "$(uname -s)" in
    Darwin) HOST_TAG="darwin-x86_64" ;; # The NDK's macOS binaries are universal under this name.
    Linux) HOST_TAG="linux-x86_64" ;;
    *) echo "Unsupported host: $(uname -s)" >&2; exit 1 ;;
esac
TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/$HOST_TAG/bin"

fail() {
    echo "build.sh: $*" >&2
    exit 1
}

check_prerequisites() {
    local catalog
    catalog="$(sed -n 's/^androidx-media3 = "\(.*\)"$/\1/p' "$REPO/gradle/libs.versions.toml")"
    [[ "$catalog" == "$MEDIA3_VERSION" ]] ||
        fail "the catalog's Media3 is $catalog but this script pins $MEDIA3_VERSION; update MEDIA3_VERSION and the pins"
    [[ -d "$TOOLCHAIN" ]] || fail "NDK $NDK_VERSION not found at $NDK"
    [[ -x "$SDK/cmake/3.22.1/bin/cmake" ]] || fail "CMake 3.22.1 not found in $SDK/cmake"
}

# Downloads what sources.sha256 lists (once) and checks every file.
fetch_sources() {
    mkdir -p "$DOWNLOADS"
    local hash path url
    while read -r hash path; do
        [[ -f "$DOWNLOADS/$path" ]] && continue
        case "$path" in
            media3/*) url="https://raw.githubusercontent.com/androidx/media/$MEDIA3_VERSION/${path#media3/}" ;;
            ffmpeg-*) url="https://ffmpeg.org/releases/$path" ;;
            *) fail "no download location for $path" ;;
        esac
        mkdir -p "$(dirname "$DOWNLOADS/$path")"
        curl -fsSL --retry 3 -o "$DOWNLOADS/$path.part" "$url"
        mv "$DOWNLOADS/$path.part" "$DOWNLOADS/$path"
    done <"$HERE/sources.sha256"
    (cd "$DOWNLOADS" && shasum -a 256 -c "$HERE/sources.sha256")
}

# Lays the module out as Media3 does and unpacks FFmpeg beside it. FFmpeg's headers and libraries are installed into
# src/main/jni/ffmpeg, where Media3's CMakeLists.txt looks for them; its source tree can't go there, because the
# release tarball's VERSION file would stand in for libc++'s <version> on a case-insensitive disk (macOS).
prepare_module() {
    rm -rf "$MODULE" "$FFMPEG_SOURCE"
    mkdir -p "$MODULE"
    cp -R "$DOWNLOADS/media3/libraries/decoder_ffmpeg/." "$MODULE/"
    tar -xJf "$DOWNLOADS/ffmpeg-$FFMPEG_VERSION.tar.xz" -C "$WORK"
}

# Refuses a configuration that is not LGPL 2.1 or that lacks a decoder asked for.
check_configuration() {
    local flag decoder
    for flag in CONFIG_GPL CONFIG_NONFREE CONFIG_VERSION3; do
        grep -q "^#define $flag 0$" config.h || fail "$flag is set: the build must be LGPL 2.1 or later only"
    done
    for decoder in "${DECODERS[@]}"; do
        flag="CONFIG_$(echo "$decoder" | tr '[:lower:]' '[:upper:]')_DECODER"
        grep -q "^#define $flag 1$" config_components.h || fail "$decoder decoder is not enabled"
    done
}

build_ffmpeg() {
    local abi="$1"
    local options=(
        --target-os=android --enable-static --disable-shared --disable-doc --disable-programs --disable-everything
        --disable-avdevice --disable-avformat --disable-swscale --disable-postproc --disable-avfilter --disable-symver
        --enable-swresample --extra-ldexeflags=-pie --disable-v4l2-m2m --disable-vulkan --disable-autodetect
        --prefix=/ --incdir=/ --libdir="/android-libs/$abi"
        --nm=llvm-nm --ar=llvm-ar --ranlib=llvm-ranlib --strip=llvm-strip
    )
    local decoder
    for decoder in "${DECODERS[@]}"; do options+=("--enable-decoder=$decoder"); done
    case "$abi" in
        armeabi-v7a)
            options+=(--arch=arm --cpu=armv7-a "--cross-prefix=armv7a-linux-androideabi$API_LEVEL-")
            options+=("--extra-cflags=-march=armv7-a -mfloat-abi=softfp" "--extra-ldflags=-Wl,--fix-cortex-a8")
            ;;
        arm64-v8a) options+=(--arch=aarch64 --cpu=armv8-a "--cross-prefix=aarch64-linux-android$API_LEVEL-") ;;
        *) fail "unknown ABI $abi" ;;
    esac
    # Built in its own tree with the toolchain on PATH, so no path of this machine ends up in the library (its
    # configuration string or its source file names).
    (
        cd "$FFMPEG_SOURCE"
        export PATH="$TOOLCHAIN:$PATH"
        ./configure "${options[@]}"
        check_configuration
        make -j"$JOBS"
        make install-libs install-headers DESTDIR="$MODULE/src/main/jni/ffmpeg"
        make clean
    )
}

publish_aar() {
    rm -rf "$HERE/maven/androidx/media3/lib-decoder-ffmpeg" "$WORK/cxx" "$WORK/aar-build"
    ANDROID_HOME="$SDK" "$REPO/gradlew" -p "$HERE/aar" --no-daemon --max-workers=3 \
        -Pffmpeg.module="$MODULE" \
        -Pffmpeg.work="$WORK" \
        -Pffmpeg.repo="$HERE/maven" \
        -Pffmpeg.ndk="$NDK_VERSION" \
        -Pffmpeg.abis="$(IFS=,; echo "${ABIS[*]}")" \
        publishReleasePublicationToThirdPartyRepository
}

report() {
    local aar="$HERE/maven/androidx/media3/lib-decoder-ffmpeg/$MEDIA3_VERSION/lib-decoder-ffmpeg-$MEDIA3_VERSION.aar"
    echo
    echo "Published $aar"
    shasum -a 256 "$aar"
    local abi
    for abi in "${ABIS[@]}"; do
        printf '%s  ' "$abi"
        unzip -p "$aar" "jni/$abi/libffmpegJNI.so" | shasum -a 256 | cut -d' ' -f1
        unzip -l "$aar" "jni/$abi/libffmpegJNI.so" | sed -n '4p'
    done
}

check_prerequisites
fetch_sources
prepare_module
for abi in "${ABIS[@]}"; do build_ffmpeg "$abi"; done
publish_aar
report
