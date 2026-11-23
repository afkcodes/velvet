package codes.afk.velvet.core.playback

import android.annotation.SuppressLint
import android.view.Display.HdrCapabilities
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

/** What the Android probe read, in platform terms: the input of [mapCapabilities]. */
internal data class ProbeReading(
    /** `Display.HdrCapabilities.HDR_TYPE_*` constants the display supports. */
    val displayHdrTypes: Collection<Int>,
    /** `MediaCodecInfo.CodecProfileLevel.profile` values of every `video/dolby-vision` decoder. */
    val dolbyVisionCodecProfiles: Collection<Int>,
    /** Media3 `C.ENCODING_*` values the audio output supports for passthrough. */
    val passthroughEncodings: Collection<Int>,
    val displayModes: List<DisplayModeInfo>,
    val currentDisplayMode: DisplayModeInfo?,
)

// HDR_TYPE_HDR10_PLUS is API 29 and the minimum is 28. The compiler copies the constant's value in, and a display below
// API 29 never reports it, so the entry is inert there.
@SuppressLint("InlinedApi")
private val hdrFormatsByDisplayType =
    mapOf(
        HdrCapabilities.HDR_TYPE_HDR10 to HdrFormat.HDR10,
        HdrCapabilities.HDR_TYPE_HDR10_PLUS to HdrFormat.HDR10_PLUS,
        HdrCapabilities.HDR_TYPE_HLG to HdrFormat.HLG,
        HdrCapabilities.HDR_TYPE_DOLBY_VISION to HdrFormat.DOLBY_VISION,
    )

/** The Media3 encodings that can be sent to the receiver untouched, and the format each one is. */
@OptIn(UnstableApi::class)
internal val passthroughFormatByEncoding: Map<Int, PassthroughFormat> =
    mapOf(
        C.ENCODING_AC3 to PassthroughFormat.AC3,
        C.ENCODING_E_AC3 to PassthroughFormat.EAC3,
        C.ENCODING_E_AC3_JOC to PassthroughFormat.EAC3_JOC,
        C.ENCODING_DOLBY_TRUEHD to PassthroughFormat.TRUEHD,
        C.ENCODING_DTS to PassthroughFormat.DTS,
        C.ENCODING_DTS_HD to PassthroughFormat.DTS_HD,
        C.ENCODING_DTS_UHD_P2 to PassthroughFormat.DTS_UHD,
    )

/** The HDR formats a display accepts, from the `Display.HdrCapabilities.HDR_TYPE_*` constants it reports. */
internal fun mapDisplayHdr(displayHdrTypes: Collection<Int>): Set<HdrFormat> =
    displayHdrTypes.mapNotNull(hdrFormatsByDisplayType::get).toSet()

/** Maps platform values to Velvet's types. Dolby Vision's codec profile constants are one bit per profile number. */
internal fun mapCapabilities(reading: ProbeReading): DeviceCapabilities =
    DeviceCapabilities(
        displayHdrFormats = mapDisplayHdr(reading.displayHdrTypes),
        dolbyVisionDecoderProfiles =
            reading.dolbyVisionCodecProfiles.filter { it > 0 }.map { Integer.numberOfTrailingZeros(it) }.toSet(),
        passthroughFormats = reading.passthroughEncodings.mapNotNull(passthroughFormatByEncoding::get).toSet(),
        displayModes = reading.displayModes,
        currentDisplayMode = reading.currentDisplayMode,
    )
