package codes.afk.velvet.core.playback

/** A high dynamic range format. */
public enum class HdrFormat {
    HDR10,
    HDR10_PLUS,
    HLG,
    DOLBY_VISION,
}

/** An audio format the device can send to the receiver untouched (bitstream passthrough). */
public enum class PassthroughFormat {
    AC3,
    EAC3,
    EAC3_JOC,
    TRUEHD,
    DTS,
    DTS_HD,
    DTS_UHD,
}

/** What this device, its screen and its audio output can do; the stream picker annotates releases with it. */
public data class DeviceCapabilities(
    /** The HDR formats the connected display accepts. */
    val displayHdrFormats: Set<HdrFormat>,
    /** The Dolby Vision profile numbers (such as 5, 7, 8) a decoder on this device supports. */
    val dolbyVisionDecoderProfiles: Set<Int>,
    /** The audio formats the device reports it can pass through to the receiver. */
    val passthroughFormats: Set<PassthroughFormat>,
    /** Every mode the display offers; empty when the display doesn't report any. */
    val displayModes: List<DisplayModeInfo>,
    /** The mode in use right now. */
    val currentDisplayMode: DisplayModeInfo?,
)
