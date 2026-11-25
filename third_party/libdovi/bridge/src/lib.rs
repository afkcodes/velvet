//! Velvet's bridge to libdovi (dovi_tool's `dolby_vision` crate): the three native methods of
//! `codes.afk.velvet.dovi.LibDovi`, which turn the RPU of a Dolby Vision profile 7 frame into a profile 8.1 one.
//!
//! Nothing here may unwind into the JVM: every native method runs inside `catch_unwind` (through
//! `EnvUnowned::with_env`, and the conversion once more on its own), and any error or panic becomes `null`.

use std::panic::catch_unwind;

use dolby_vision::rpu::ConversionMode;
use dolby_vision::rpu::dovi_rpu::DoviRpu;
use jni::objects::{JByteArray, JClass, JString};
use jni::sys::{jboolean, jint};
use jni::{Env, EnvUnowned, Outcome};

/// The `dolby_vision` crate this library is built with, as Cargo.lock pins it (a test checks they agree).
pub const DOLBY_VISION_VERSION: &str = "3.4.0";

/// Converts one HEVC UNSPEC62 NAL unit, from its two-byte header on, as it stands in a frame (with its emulation
/// prevention bytes), into the same NAL unit carrying the RPU as profile 8.1: dovi_tool's mode 2, which keeps the
/// dynamic metadata and makes the mapping an identity, so a profile 8 decoder takes the base layer alone.
///
/// `None` when the bytes are not a valid profile 7 or 8 RPU. Never panics.
pub fn convert_to_profile_81(nal: &[u8]) -> Option<Vec<u8>> {
    catch_unwind(|| convert(nal)).ok().flatten()
}

fn convert(nal: &[u8]) -> Option<Vec<u8>> {
    let mut rpu = DoviRpu::parse_unspec62_nalu(nal).ok()?;
    // Profile 5 would also "convert", but its base layer is not HDR10; it never belongs in a profile 7 stream.
    if !matches!(rpu.dovi_profile, 7 | 8) {
        return None;
    }
    rpu.convert_with_mode(ConversionMode::To81).ok()?;
    rpu.write_hevc_unspec62_nalu().ok()
}

/// `static native boolean isLoaded()`: true once the library is loaded and its methods are bound.
#[unsafe(no_mangle)]
pub extern "system" fn Java_codes_afk_velvet_dovi_LibDovi_isLoaded<'local>(
    _env: EnvUnowned<'local>,
    _class: JClass<'local>,
) -> jboolean {
    true
}

/// `static native String version()`: the `dolby_vision` crate's version, such as "3.4.0"; null on failure.
#[unsafe(no_mangle)]
pub extern "system" fn Java_codes_afk_velvet_dovi_LibDovi_version<'local>(
    mut env: EnvUnowned<'local>,
    _class: JClass<'local>,
) -> JString<'local> {
    let outcome = env.with_env(|env| -> jni::errors::Result<JString<'local>> {
        Ok(env.new_string(DOLBY_VISION_VERSION).unwrap_or_else(|_| cleared(env)))
    });
    or_null(outcome.into_outcome())
}

/// `static native byte[] convertRpu(byte[] nal, int offset, int length)`: [convert_to_profile_81] over
/// `nal[offset, offset + length)`; null when that is not a valid RPU, the range is out of bounds or anything fails.
#[unsafe(no_mangle)]
pub extern "system" fn Java_codes_afk_velvet_dovi_LibDovi_convertRpu<'local>(
    mut env: EnvUnowned<'local>,
    _class: JClass<'local>,
    nal: JByteArray<'local>,
    offset: jint,
    length: jint,
) -> JByteArray<'local> {
    let outcome = env.with_env(|env| -> jni::errors::Result<JByteArray<'local>> {
        Ok(convert_region(env, &nal, offset, length).unwrap_or_else(|| cleared(env)))
    });
    or_null(outcome.into_outcome())
}

/// Copies the NAL unit out of the Java array (an RPU is a few hundred bytes), converts it and hands back a new array.
fn convert_region<'local>(
    env: &mut Env<'local>,
    nal: &JByteArray<'local>,
    offset: jint,
    length: jint,
) -> Option<JByteArray<'local>> {
    let mut bytes = vec![0i8; usize::try_from(length).ok()?];
    nal.get_region(env, offset, &mut bytes).ok()?;
    let converted = convert_to_profile_81(as_unsigned(&bytes))?;
    env.byte_array_from_slice(&converted).ok()
}

fn as_unsigned(bytes: &[i8]) -> &[u8] {
    // SAFETY: i8 and u8 have the same size and alignment, and every bit pattern is valid for both.
    unsafe { std::slice::from_raw_parts(bytes.as_ptr().cast::<u8>(), bytes.len()) }
}

/// A null reference, with any Java exception a failed call left pending cleared, so the caller just sees null.
fn cleared<T: Default>(env: &Env<'_>) -> T {
    if env.exception_check() {
        env.exception_clear();
    }
    T::default()
}

fn or_null<T: Default>(outcome: Outcome<T, jni::errors::Error>) -> T {
    match outcome {
        Outcome::Ok(value) => value,
        Outcome::Err(_) | Outcome::Panic(_) => T::default(),
    }
}

#[cfg(test)]
mod tests;
