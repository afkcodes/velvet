package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector

/** A Dolby Vision stream as its codec string says it: `dvhe.07.06` is profile 7, level 6, on an HEVC base layer. */
internal data class DolbyVisionStream(val baseCodec: BaseCodec, val profile: Int, val level: Int) {
    enum class BaseCodec {
        HEVC,
        AVC,
        AV1,
    }

    /**
     * Whether an HEVC decoder can play the stream's base layer by ignoring the rest: profile 7 (the enhancement layer
     * and the RPU are separate NAL units an HEVC decoder skips) and profile 8 (the RPU is). Profile 5 has no compatible
     * base layer: its picture is not viewable without a Dolby Vision decoder.
     */
    val hasHevcBaseLayer: Boolean
        get() = baseCodec == BaseCodec.HEVC && profile in BASE_LAYER_PROFILES

    companion object {
        private val codecString = Regex("""\b(dvhe|dvh1|dvav|dva1|dav1)\.(\d{2})\.(\d{2})""")
        private val baseCodecs =
            mapOf(
                "dvhe" to BaseCodec.HEVC,
                "dvh1" to BaseCodec.HEVC,
                "dvav" to BaseCodec.AVC,
                "dva1" to BaseCodec.AVC,
                "dav1" to BaseCodec.AV1,
            )
        private val BASE_LAYER_PROFILES = setOf(7, 8)

        /** The stream a format is, or null when its codec string is not a Dolby Vision one. */
        fun of(format: Format): DolbyVisionStream? {
            val (prefix, profile, level) = codecString.find(format.codecs.orEmpty())?.destructured ?: return null
            return DolbyVisionStream(baseCodecs.getValue(prefix), profile.toInt(), level.toInt())
        }
    }
}

/** One profile and level a Dolby Vision decoder reports it can play, as the numbers of the codec string. */
internal data class DolbyVisionSupport(val profile: Int, val level: Int)

/** A Dolby Vision decoder of the device and what it plays. */
internal data class DolbyVisionDecoder(val name: String, val supports: List<DolbyVisionSupport>)

/** How the video decoders are chosen for a stream. */
internal enum class VideoRoute {
    /** Whatever Media3 does with the format: the stream is not Dolby Vision, or a Dolby Vision decoder plays it. */
    AS_IS,

    /**
     * Profile 7 made into 8.1 while it plays ([Profile7TrackOutput]): no Dolby Vision decoder here takes profile 7, one
     * takes profile 8 at the stream's level, and libdovi converts.
     */
    CONVERT_TO_8_1,

    /** The stream's HEVC base layer, as HDR10: no Dolby Vision decoder on the device plays the stream. */
    BASE_LAYER,
}

/**
 * Plays what a device cannot decode as Dolby Vision some other way. Media3 picks the device's Dolby Vision decoder for
 * any Dolby Vision stream, even one whose profile it does not support (a phone's decoder takes profiles 4, 5, 8 and 9,
 * not the 7 of a UHD Blu-ray remux), and then nothing is ever shown; it falls back to HEVC only for profiles 4 and 8,
 * and only when the screen is not Dolby Vision. Profile 7 is converted to 8.1 where a decoder takes profile 8
 * ([Profile7Conversion]); anything else no decoder plays, and profile 7 where it can't be converted, plays its base
 * layer as HDR10.
 */
internal object DolbyVisionFallback {
    // The decoder is told about a base layer with this HEVC Main 10, level 5.1 string: a 4K HDR10 stream.
    private const val HEVC_MAIN_10_LEVEL_5_1 = "hvc1.2.4.L153.B0"
    private const val PROFILE_7 = 7
    private const val PROFILE_8 = 8

    /**
     * @param stream the stream's Dolby Vision profile and level, null when it is not Dolby Vision.
     * @param decoders the device's Dolby Vision decoders and what each can play.
     * @param canConvert whether profile 7 can be converted here (libdovi loads, and the screen shows Dolby Vision);
     *   asked only for a profile 7 stream that a decoder would take as profile 8, so libdovi is loaded only where it is
     *   needed.
     */
    fun route(
        stream: DolbyVisionStream?,
        decoders: List<DolbyVisionDecoder>,
        canConvert: () -> Boolean = { false },
    ): VideoRoute =
        when {
            stream == null || !stream.hasHevcBaseLayer -> VideoRoute.AS_IS
            decoders.any { supports(it.supports, stream.profile, stream.level) } -> VideoRoute.AS_IS
            stream.profile == PROFILE_7 &&
                decoders.any { supports(it.supports, PROFILE_8, stream.level) } &&
                canConvert() -> VideoRoute.CONVERT_TO_8_1
            else -> VideoRoute.BASE_LAYER
        }

    // Levels grow with the number: a decoder that plays level 9 plays level 6 too.
    private fun supports(decoder: List<DolbyVisionSupport>, profile: Int, level: Int): Boolean = decoder.any {
        it.profile == profile && it.level >= level
    }

    /** The format as an HEVC stream, which is all the decoder is told about a base layer. */
    @OptIn(UnstableApi::class)
    fun asBaseLayer(format: Format): Format =
        format.buildUpon().setSampleMimeType(MimeTypes.VIDEO_H265).setCodecs(HEVC_MAIN_10_LEVEL_5_1).build()

    /** What the device's Dolby Vision decoders can play, asked of the same [selector] that orders every decoder. */
    @OptIn(UnstableApi::class)
    fun decodersOf(selector: MediaCodecSelector): List<DolbyVisionDecoder> =
        selector
            .getDecoderInfos(MimeTypes.VIDEO_DOLBY_VISION, /* requiresSecureDecoder= */ false, /* tunneling= */ false)
            .map { info ->
                DolbyVisionDecoder(
                    info.name,
                    info.capabilities?.profileLevels.orEmpty().map {
                        // The platform names a profile or a level by one bit: DvheDtb is bit 7 (profile 7), Uhd24 is
                        // bit 5 (level 6).
                        DolbyVisionSupport(
                            profile = Integer.numberOfTrailingZeros(it.profile),
                            level = Integer.numberOfTrailingZeros(it.level) + 1,
                        )
                    },
                )
            }
}
