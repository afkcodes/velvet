#!/usr/bin/env bash
# Rebuilds libvelvet_dovi.so, Velvet's JNI bridge to libdovi (dovi_tool's dolby_vision crate), from pinned sources, and
# publishes it with its Java binding as an AAR (ADR 0011, amended 2026-11-25).
#
#   third_party/libdovi/build.sh
#
# 1. Checks that sources.sha256 lists exactly the crates Cargo.lock pins, downloads them into a Cargo home of its own
#    (target/cargo-home, so nothing from this machine's Cargo cache or configuration is used) and checks every archive
#    against sources.sha256. Cargo checks them against Cargo.lock as well.
# 2. Runs the bridge's tests on this machine (cargo test), then builds it with cargo-ndk for armeabi-v7a (Fire TV
#    sticks) and arm64-v8a (phones) at API 28 with the NDK below: release, LTO, stripped, offline and --locked.
# 3. Checks each library: the three JNI methods and nothing else exported, 16 KB pages on arm64-v8a, no path of this
#    machine inside.
# 4. Packages the libraries with LibDovi.java (aar/) and publishes the AAR to third_party/libdovi/maven, where the app's
#    build finds it (settings.gradle.kts). An ordinary build never runs this script and needs no Rust and no NDK.
#
# Work files go to third_party/libdovi/target (ignored by git). Needs: Rust 1.99.1 with the aarch64-linux-android and
# armv7-linux-androideabi targets, cargo-ndk, shasum, and the NDK below in the Android SDK (ANDROID_HOME, else
# ~/Library/Android/sdk).
set -euo pipefail

DOLBY_VISION_VERSION="3.4.0" # Must equal libdovi in gradle/libs.versions.toml and the bridge's Cargo.lock (checked).
RUST_VERSION="1.99.1"
NDK_VERSION="29.0.14206865" # NDK r29
API_LEVEL="28"              # Velvet's minSdk (Fire OS 7).
ABIS=(armeabi-v7a arm64-v8a)
LIBRARY="libvelvet_dovi.so"
EXPORTS="Java_codes_afk_velvet_dovi_LibDovi_convertRpu Java_codes_afk_velvet_dovi_LibDovi_isLoaded Java_codes_afk_velvet_dovi_LibDovi_version"

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO="$(cd "$HERE/../.." && pwd)"
BRIDGE="$HERE/bridge"
WORK="$HERE/target"
JNI_LIBS="$WORK/jniLibs"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}"
NDK="$SDK/ndk/$NDK_VERSION"

case "$(uname -s)" in
    Darwin) HOST_TAG="darwin-x86_64" ;; # The NDK's macOS binaries are universal under this name.
    Linux) HOST_TAG="linux-x86_64" ;;
    *) echo "Unsupported host: $(uname -s)" >&2; exit 1 ;;
esac
TOOLCHAIN="$NDK/toolchains/llvm/prebuilt/$HOST_TAG/bin"

# Cargo runs with its own home and the NDK given explicitly; nothing of this machine's Cargo setup is read.
export CARGO_HOME="$WORK/cargo-home"
export CARGO_TARGET_DIR="$WORK/cargo"
export ANDROID_NDK_HOME="$NDK"
export PATH="$HOME/.cargo/bin:$PATH" # rustup's cargo and rustc, and cargo-ndk

fail() {
    echo "build.sh: $*" >&2
    exit 1
}

check_prerequisites() {
    local catalog rust
    catalog="$(sed -n 's/^libdovi = "\(.*\)"$/\1/p' "$REPO/gradle/libs.versions.toml")"
    [[ "$catalog" == "$DOLBY_VISION_VERSION" ]] ||
        fail "the catalog's libdovi is $catalog but this script pins $DOLBY_VISION_VERSION"
    grep -q "^dolby_vision = { version = \"=$DOLBY_VISION_VERSION\"" "$BRIDGE/Cargo.toml" ||
        fail "bridge/Cargo.toml does not pin dolby_vision $DOLBY_VISION_VERSION"
    rust="$(rustc --version | cut -d' ' -f2)"
    [[ "$rust" == "$RUST_VERSION" ]] || fail "rustc is $rust; this script pins $RUST_VERSION"
    command -v cargo-ndk >/dev/null || fail "cargo-ndk not found (cargo install cargo-ndk)"
    [[ -d "$TOOLCHAIN" ]] || fail "NDK $NDK_VERSION not found at $NDK"
}

# Every crate Cargo.lock pins from crates.io, as sources.sha256 lists it: "<sha256>  <name>-<version>.crate".
locked_crates() {
    awk '
        /^\[\[package\]\]/ { name = ""; version = "" }
        /^name = /         { gsub(/"/, "", $3); name = $3 }
        /^version = /      { gsub(/"/, "", $3); version = $3 }
        /^checksum = /     { gsub(/"/, "", $3); print $3 "  " name "-" version ".crate" }
    ' "$BRIDGE/Cargo.lock" | sort -k2
}

# Downloads the pinned crates (once) and checks every archive.
fetch_sources() {
    diff <(locked_crates) <(sort -k2 "$HERE/sources.sha256") >/dev/null ||
        fail "sources.sha256 does not list exactly the crates Cargo.lock pins"
    cargo fetch --locked --manifest-path "$BRIDGE/Cargo.toml"
    local cache
    cache="$(find "$CARGO_HOME/registry/cache" -mindepth 1 -maxdepth 1 -type d | head -n 1)"
    (cd "$cache" && shasum -a 256 -c "$HERE/sources.sha256")
}

# Source paths in the library (in the messages of the panics it catches) start at these names instead.
remapped_paths() {
    printf -- '--remap-path-prefix=%s=/cargo --remap-path-prefix=%s=/velvet_dovi --remap-path-prefix=%s=/rust' \
        "$CARGO_HOME" "$BRIDGE" "$(rustc --print sysroot)"
}

build_libraries() {
    cargo test --locked --offline --manifest-path "$BRIDGE/Cargo.toml"
    rm -rf "$JNI_LIBS"
    local targets=() abi
    for abi in "${ABIS[@]}"; do targets+=(-t "$abi"); done
    # cargo-ndk reads the crate from the directory it runs in.
    (
        cd "$BRIDGE"
        RUSTFLAGS="$(remapped_paths)" cargo ndk "${targets[@]}" -P "$API_LEVEL" -o "$JNI_LIBS" \
            build --release --locked --offline
    )
}

# Refuses a library that exports more than the JNI methods, isn't aligned for 16 KB pages on arm64-v8a (Android 15+
# devices with 16 KB pages) or carries a path of this machine.
check_library() {
    local abi="$1" library="$JNI_LIBS/$1/$LIBRARY" exports alignments
    exports="$("$TOOLCHAIN/llvm-nm" -D --defined-only "$library" | awk '$2 == "T" { print $3 }' | sort | xargs)"
    [[ "$exports" == "$EXPORTS" ]] || fail "$abi exports: $exports"
    if [[ "$abi" == "arm64-v8a" ]]; then
        alignments="$("$TOOLCHAIN/llvm-readelf" -lW "$library" | awk '$1 == "LOAD" { print $NF }' | sort -u | xargs)"
        [[ "$alignments" == "0x4000" ]] || fail "$abi is not aligned for 16 KB pages: $alignments"
    fi
    if strings "$library" | grep -q -e "$HOME" -e "$REPO"; then fail "$abi holds a path of this machine"; fi
}

publish_aar() {
    rm -rf "$HERE/maven/codes/afk/velvet/thirdparty/libdovi" "$WORK/aar-build"
    ANDROID_HOME="$SDK" "$REPO/gradlew" -p "$HERE/aar" --no-daemon --max-workers=3 \
        -Plibdovi.version="$DOLBY_VISION_VERSION" \
        -Plibdovi.jniLibs="$JNI_LIBS" \
        -Plibdovi.work="$WORK" \
        -Plibdovi.repo="$HERE/maven" \
        -Plibdovi.ndk="$NDK_VERSION" \
        publishReleasePublicationToThirdPartyRepository
}

report() {
    local aar="$HERE/maven/codes/afk/velvet/thirdparty/libdovi/$DOLBY_VISION_VERSION/libdovi-$DOLBY_VISION_VERSION.aar"
    echo
    echo "Published $aar ($(wc -c <"$aar" | tr -d ' ') bytes)"
    shasum -a 256 "$aar"
    local abi
    for abi in "${ABIS[@]}"; do
        printf '%s  %s bytes  ' "$abi" "$(unzip -p "$aar" "jni/$abi/$LIBRARY" | wc -c | tr -d ' ')"
        unzip -p "$aar" "jni/$abi/$LIBRARY" | shasum -a 256 | cut -d' ' -f1
    done
}

check_prerequisites
fetch_sources
build_libraries
for abi in "${ABIS[@]}"; do check_library "$abi"; done
publish_aar
report
