package codes.afk.velvet.core.model

private const val PROFILE_5 = 5
private const val PROFILE_7 = 7
private const val PROFILE_8 = 8

// How well a release plays on this device. The facts about a release (its traits) and about the device (its
// capabilities) are plain types here, so ranking can weigh one against the other without seeing Media3.

/** A video codec the device may or may not decode. */
public enum class VideoCodec {
    Avc,
    Hevc,
    Av1,
}

/** A Dolby Vision profile as far as playing it is concerned; [number] is the one of the codec string (`dvhe.07`). */
public enum class DolbyVisionProfile(public val number: Int) {
    /** Single layer with no HDR10 base: shown only by a Dolby Vision decoder. */
    Profile5(PROFILE_5),

    /** UHD Blu-ray: an HEVC base layer, an enhancement layer and an RPU. */
    Profile7(PROFILE_7),

    /** An RPU over an HEVC base layer, which is HDR10 in 8.1: web releases and re-encodes. */
    Profile8(PROFILE_8),
}

/**
 * The Dolby Vision profile a release has, and whether its name says so. Names rarely do, so [stated] false means the
 * profile is a guess from the source and the other tags (see `traitsOf`): never show it as fact.
 */
public data class DolbyVisionTrait(val profile: DolbyVisionProfile, val stated: Boolean)

/** What a release's name, description and Search API details say about what playing it takes. Null: not said. */
public data class ReleaseTraits(
    val videoCodec: VideoCodec?,
    val resolution: Resolution?,
    val dynamicRange: DynamicRange?,
    /** Set exactly when [dynamicRange] is [DynamicRange.DolbyVision]. */
    val dolbyVision: DolbyVisionTrait?,
)

/** How this device plays a Dolby Vision profile. */
public enum class DolbyVisionPlayback {
    /** A decoder takes the profile (profile 7 converted to 8.1 while it plays), so its Dolby Vision is decoded. */
    DolbyVision,

    /** No decoder takes it, but its HEVC base layer plays as HDR10. */
    BaseLayer,

    /** Nothing plays it (profile 5 with no Dolby Vision decoder: it has no base layer). */
    None,
}

/** How well a release plays here, best first. It only orders releases: nothing is hidden or refused for it. */
public enum class PlaybackFit {
    /** Everything in it is shown or heard as it was mastered. */
    AsMade,

    /** It plays but loses something: Dolby Vision shown as HDR10, HDR on a screen without it. */
    Reduced,

    /** The device can't play it: no decoder for its codec or size, or Dolby Vision profile 5 with no decoder. */
    WontPlay,
}

/**
 * What this device, its screen and its decoders do with the traits of a release. Read once: it does not change while
 * the app runs (a TV's HDMI changing is ignored). Implemented in `:core:playback`, the only module that sees Media3.
 *
 * Audio is not asked. Atmos and DTS:X play as their bed on phones and on most TVs, which would mark nearly every modern
 * release reduced, and the bed is still the best sound the release has; every other format has a decoder in the app
 * (`third_party/ffmpeg`), and releases carry several tracks. Sound never decides what plays, so it stays out of the
 * order.
 */
public interface PlaybackCapabilities {
    /** How the device plays a Dolby Vision [profile] (not whether the screen shows it: see [showsHdr]). */
    public fun dolbyVision(profile: DolbyVisionProfile): DolbyVisionPlayback

    /** Whether the screen shows [format] as it is (Dolby Vision, HDR10+ or HDR10). */
    public fun showsHdr(format: DynamicRange): Boolean

    /** Whether the device decodes [codec] at [resolution]'s height: in hardware, or in software up to Full HD. */
    public fun decodes(codec: VideoCodec, resolution: Resolution): Boolean

    /**
     * How many lines of picture the screen shows at most: the short side of its largest mode (1080 on a 1080 × 2400
     * phone, 2160 on a 4K TV); null when it can't be read. A release taller than this shows no more detail here.
     */
    public fun screenHeight(): Int?
}
