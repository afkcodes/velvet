package codes.afk.velvet.core.model

// What a release offers, as facts rather than words: each screen chooses how to say them ("4K" on Home's hero, "2160p"
// in a release row). Every enum lists its values best first, so the best of several is the smallest.

private const val EIGHT_K_LINES = 4320
private const val UHD_LINES = 2160
private const val FULL_HD_LINES = 1080
private const val HD_LINES = 720
private const val SD_LINES = 480

/** How many lines of picture a release has. */
public enum class Resolution(public val height: Int) {
    EightK(EIGHT_K_LINES),
    Uhd(UHD_LINES),
    FullHd(FULL_HD_LINES),
    Hd(HD_LINES),
    Sd(SD_LINES),
}

/** The high-dynamic-range format a release is mastered in. A release in standard dynamic range has none. */
public enum class DynamicRange {
    DolbyVision,
    Hdr10Plus,
    Hdr10,
}

/**
 * How a release was made, as its name says: a disc's video whole (a remux), a disc re-encoded (a BluRay), or taken from
 * a streaming service (whole, a WEB-DL, or captured, a WEBRip).
 */
public enum class ReleaseSource {
    Remux,
    BluRay,
    WebDl,
    WebRip,
}

/** What a release's sound offers beyond stereo: object-based Atmos, then surround by its channel layout. */
public enum class AudioFormat {
    Atmos,
    Surround71,
    Surround51,
}

/**
 * The best a video is offered in. Each of [resolution], [dynamicRange] and [audio] is the best that any of its playable
 * releases says it has, chosen on its own (the 4K release and the Atmos one may differ), or null when none says.
 * [captions] is true when the add-ons offer at least one subtitle for the video.
 */
public data class QualitySummary(
    val resolution: Resolution?,
    val dynamicRange: DynamicRange?,
    val audio: AudioFormat?,
    val captions: Boolean,
)
