package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Reads what a video format says of itself beyond its size ([VideoDetails]). Pure, so it is tested without a player.
 */
@OptIn(UnstableApi::class)
internal object VideoDetailsMapping {
    private val primaries =
        mapOf(C.COLOR_SPACE_BT709 to "BT.709", C.COLOR_SPACE_BT601 to "BT.601", C.COLOR_SPACE_BT2020 to "BT.2020")
    private val transfers =
        mapOf(
            C.COLOR_TRANSFER_SDR to "SDR",
            C.COLOR_TRANSFER_ST2084 to "PQ",
            C.COLOR_TRANSFER_HLG to "HLG",
            C.COLOR_TRANSFER_SRGB to "sRGB",
            C.COLOR_TRANSFER_GAMMA_2_2 to "Gamma 2.2",
            C.COLOR_TRANSFER_LINEAR to "Linear",
        )
    private val ranges = mapOf(C.COLOR_RANGE_LIMITED to "Limited", C.COLOR_RANGE_FULL to "Full")
    private val matroska = setOf(MimeTypes.VIDEO_MATROSKA, MimeTypes.VIDEO_WEBM)
    private const val SQUARE_TOLERANCE = 0.001f

    fun details(format: Format, dolbyVision: DolbyVisionStream?): VideoDetails {
        val codec = CodecStrings.parse(format.codecs)
        val colour = format.colorInfo
        return VideoDetails(
            codecString = format.codecs,
            profile = codec?.profile,
            level = codec?.level,
            tier = codec?.tier,
            bitDepth = colour?.lumaBitdepth?.takeIf { it != Format.NO_VALUE } ?: codec?.bitDepth,
            colour = colour?.let(::colourOf),
            mastering =
                colour?.hdrStaticInfo?.let { mastering(it, matroskaDefaults = format.containerMimeType in matroska) },
            pixelAspectRatio = format.pixelWidthHeightRatio.takeIf { abs(it - 1f) > SQUARE_TOLERANCE && it > 0f },
            dolbyVisionLevel = dolbyVision?.level,
        )
    }

    /** The colour's standard names; null when the stream names none of them. */
    fun colourOf(info: ColorInfo): VideoColour? {
        val colour =
            VideoColour(
                primaries = primaries[info.colorSpace],
                transfer = transfers[info.colorTransfer],
                range = ranges[info.colorRange],
            )
        return colour.takeUnless { it.primaries == null && it.transfer == null && it.range == null }
    }

    /**
     * Decodes HDR static metadata as Media3 writes it (`ColorInfo.hdrStaticInfo`, CTA-861.3 type 1, little-endian): a
     * type byte of 0, the three primaries and the white point (eight 16-bit chromaticities), then the mastering
     * display's most and least light, MaxCLL and MaxFALL. Media3 keeps the mastering light in whole nits. A value of 0
     * is unknown, but for the black level, which is truly below half a nit.
     *
     * Media3's Matroska reader puts 1000 and 200 in MaxCLL and MaxFALL when the file has neither ([matroskaDefaults]):
     * from a Matroska file that pair is left out, since it may not be the file's.
     */
    fun mastering(bytes: ByteArray, matroskaDefaults: Boolean = false): HdrMastering? {
        if (bytes.size < STATIC_INFO_SIZE || bytes[0] != TYPE_1) return null
        val values = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        fun at(index: Int): Int = values.getShort(LUMINANCE_AT + index * Short.SIZE_BYTES).toInt() and UNSIGNED_SHORT
        val maxNits = at(MAX_LIGHT).takeIf { it > 0 }
        val maxCll = at(MAX_CLL)
        val maxFall = at(MAX_FALL)
        val defaults = matroskaDefaults && maxCll == MATROSKA_MAX_CLL && maxFall == MATROSKA_MAX_FALL
        val mastering =
            HdrMastering(
                maxNits = maxNits,
                minNits = at(MIN_LIGHT).takeIf { maxNits != null },
                maxContentLight = maxCll.takeIf { it > 0 && !defaults },
                maxFrameAverageLight = maxFall.takeIf { it > 0 && !defaults },
            )
        return mastering.takeUnless { it == HdrMastering() }
    }

    private const val STATIC_INFO_SIZE = 25
    private const val TYPE_1: Byte = 0
    private const val LUMINANCE_AT = 17
    private const val MAX_LIGHT = 0
    private const val MIN_LIGHT = 1
    private const val MAX_CLL = 2
    private const val MAX_FALL = 3
    private const val UNSIGNED_SHORT = 0xFFFF
    private const val MATROSKA_MAX_CLL = 1000
    private const val MATROSKA_MAX_FALL = 200
}
