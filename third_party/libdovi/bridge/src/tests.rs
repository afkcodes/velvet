//! Host tests (`cargo test` on the build machine). The RPUs in `fixtures/` are dovi_tool's test assets (MIT, see
//! `fixtures/LICENSE-dovi_tool`): a profile 7 MEL and a profile 7 FEL RPU, and the MEL one as dovi_tool converts it
//! to 8.1. Each file is an Annex B start code followed by the RPU without its NAL header.

use dolby_vision::rpu::dovi_rpu::DoviRpu;
use dolby_vision::rpu::rpu_data_nlq::DoviELType;

use super::{DOLBY_VISION_VERSION, convert_to_profile_81};

const MEL: &[u8] = include_bytes!("../fixtures/mel_orig.bin");
const FEL: &[u8] = include_bytes!("../fixtures/fel_orig.bin");
const MEL_AS_81: &[u8] = include_bytes!("../fixtures/mel_to_81.bin");

/// The UNSPEC62 NAL unit as it stands in a frame: the header 0x7C01 (type 62, layer 0, temporal id 0), then the RPU.
fn nal_unit(fixture: &[u8]) -> Vec<u8> {
    [&[0x7C, 0x01], &fixture[4..]].concat()
}

fn parsed(nal: &[u8]) -> DoviRpu {
    DoviRpu::parse_unspec62_nalu(nal).expect("a valid RPU")
}

#[test]
fn the_fixtures_are_profile_7_with_both_kinds_of_enhancement_layer() {
    assert_eq!(7, parsed(&nal_unit(MEL)).dovi_profile);
    assert_eq!(Some(DoviELType::MEL), parsed(&nal_unit(MEL)).el_type);
    assert_eq!(7, parsed(&nal_unit(FEL)).dovi_profile);
    assert_eq!(Some(DoviELType::FEL), parsed(&nal_unit(FEL)).el_type);
}

#[test]
fn a_profile_7_mel_rpu_becomes_exactly_what_dovi_tool_makes_of_it() {
    let converted = convert_to_profile_81(&nal_unit(MEL)).expect("converted");

    assert_eq!(nal_unit(MEL_AS_81), converted);
}

#[test]
fn a_profile_7_fel_rpu_becomes_a_profile_8_1_rpu() {
    let converted = convert_to_profile_81(&nal_unit(FEL)).expect("converted");

    assert_eq!(&[0x7C, 0x01], &converted[..2], "still an UNSPEC62 NAL unit on layer 0");
    let rpu = parsed(&converted);
    assert_eq!(8, rpu.dovi_profile);
    assert_eq!(None, rpu.el_type, "no enhancement layer left to map");
    assert_eq!(1, rpu.header.vdr_rpu_profile);
    assert!(!rpu.header.bl_video_full_range_flag, "an HDR10 base layer is limited range");
    assert!(!rpu.header.el_spatial_resampling_filter_flag);
    assert!(rpu.header.disable_residual_flag);
    assert!(rpu.vdr_dm_data.is_some(), "the dynamic metadata is kept");
    let mapping = rpu.rpu_data_mapping.expect("a mapping");
    assert!(mapping.nlq.is_none());
    assert!(mapping.nlq_method_idc.is_none());
}

#[test]
fn converting_twice_changes_nothing_more() {
    let once = convert_to_profile_81(&nal_unit(FEL)).expect("converted");

    assert_eq!(Some(once.clone()), convert_to_profile_81(&once));
}

#[test]
fn anything_that_is_not_a_whole_rpu_is_refused_without_a_panic() {
    let nal = nal_unit(MEL);
    for length in 0..nal.len() {
        assert_eq!(None, convert_to_profile_81(&nal[..length]), "cut at {length}");
    }
    let mut corrupted = nal.clone();
    corrupted[40] ^= 0xFF;
    assert_eq!(None, convert_to_profile_81(&corrupted), "the CRC no longer matches");
    assert_eq!(None, convert_to_profile_81(&[0x7E, 0x01, 0x40, 0x01, 0x0C]), "an enhancement layer NAL unit");
}

#[test]
fn the_reported_version_is_the_one_cargo_lock_pins() {
    let lock = include_str!("../Cargo.lock");
    let pinned = lock
        .split("[[package]]")
        .find(|package| package.contains("name = \"dolby_vision\""))
        .and_then(|package| package.lines().find_map(|line| line.strip_prefix("version = \"")))
        .map(|version| version.trim_end_matches('"'));

    assert_eq!(Some(DOLBY_VISION_VERSION), pinned);
}
