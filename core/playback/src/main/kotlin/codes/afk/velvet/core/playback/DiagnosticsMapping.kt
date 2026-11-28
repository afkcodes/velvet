package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util

/**
 * Whether an audio output opened with [outputEncoding] (a `C.ENCODING_*`) sends the sound on as a bitstream, to a
 * receiver that decodes it, rather than as PCM Velvet decoded. The stats and the player's state both ask this.
 */
@OptIn(UnstableApi::class)
internal fun passesThrough(outputEncoding: Int): Boolean = !Util.isEncodingLinearPcm(outputEncoding)

/** Reads what the stats overlay shows out of Media3's formats. Pure, so it is tested without a player. */
@OptIn(UnstableApi::class)
internal object DiagnosticsMapping {
    private val videoCodecNames =
        mapOf(
            MimeTypes.VIDEO_H264 to "H.264",
            MimeTypes.VIDEO_H265 to "HEVC",
            MimeTypes.VIDEO_AV1 to "AV1",
            MimeTypes.VIDEO_VP9 to "VP9",
            MimeTypes.VIDEO_VP8 to "VP8",
            MimeTypes.VIDEO_MPEG2 to "MPEG-2",
            MimeTypes.VIDEO_MP4V to "MPEG-4",
            MimeTypes.VIDEO_VC1 to "VC-1",
        )

    private val dolbyVisionBaseCodecs =
        mapOf(
            DolbyVisionStream.BaseCodec.HEVC to "HEVC",
            DolbyVisionStream.BaseCodec.AVC to "H.264",
            DolbyVisionStream.BaseCodec.AV1 to "AV1",
        )

    // The stats name a stream's codec as engineers do; track labels use the names on the box (TrackLabeler).
    private val audioCodecNames =
        mapOf(
            MimeTypes.AUDIO_AC3 to "AC-3",
            MimeTypes.AUDIO_E_AC3 to "E-AC-3",
            MimeTypes.AUDIO_E_AC3_JOC to "E-AC-3 JOC",
            MimeTypes.AUDIO_AC4 to "AC-4",
            MimeTypes.AUDIO_TRUEHD to "TrueHD",
            MimeTypes.AUDIO_DTS to "DTS",
            MimeTypes.AUDIO_DTS_HD to "DTS-HD",
            MimeTypes.AUDIO_DTS_EXPRESS to "DTS Express",
            MimeTypes.AUDIO_DTS_UHD_P2 to "DTS:X",
        )

    private val outputEncodingNames =
        mapOf(
            C.ENCODING_AC3 to "AC-3",
            C.ENCODING_E_AC3 to "E-AC-3",
            C.ENCODING_E_AC3_JOC to "E-AC-3 JOC",
            C.ENCODING_DOLBY_TRUEHD to "TrueHD",
            C.ENCODING_DTS to "DTS",
            C.ENCODING_DTS_HD to "DTS-HD",
            C.ENCODING_DTS_UHD_P2 to "DTS:X",
            C.ENCODING_PCM_8BIT to "PCM 8-bit",
            C.ENCODING_PCM_16BIT to "PCM 16-bit",
            C.ENCODING_PCM_24BIT to "PCM 24-bit",
            C.ENCODING_PCM_32BIT to "PCM 32-bit",
            C.ENCODING_PCM_FLOAT to "PCM float",
        )

    /**
     * @param dolbyVisionDecoders the names of the device's Dolby Vision decoders, to tell which one plays the stream.
     */
    fun video(format: Format, decoderName: String?, dolbyVisionDecoders: Set<String> = emptySet()): VideoDiagnostics {
        val dolbyVision = DolbyVisionStream.of(format)
        val isDolbyVision = format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION || dolbyVision != null
        // A converted stream's format names the profile its decoder is given; the stats name the stream's own too.
        val converted = format.conversionToProfile81()
        val profile = dolbyVision?.let { dolbyVisionProfile(it.profile, format) }
        return VideoDiagnostics(
            codec = videoCodecName(format, dolbyVision),
            widthPx = format.width,
            heightPx = format.height,
            frameRate = format.frameRate.takeIf { it != Format.NO_VALUE.toFloat() && it > 0f },
            hdr = if (isDolbyVision) HdrFormat.DOLBY_VISION else hdrOf(format),
            dolbyVisionProfile = converted?.fromProfile?.toString() ?: profile,
            decoderName = decoderName,
            baseLayerOnly = isDolbyVision && decoderName != null && decoderName !in dolbyVisionDecoders,
            dolbyVisionConversion =
                converted?.let { DolbyVisionConversion(toProfile = profile.orEmpty(), converter = it.library) },
            details = VideoDetailsMapping.details(format, dolbyVision),
            bitrate = declaredBitrate(format),
        )
    }

    /** The bitrates the container declares for [format]'s track: none, either or both. */
    fun declaredBitrate(format: Format): TrackBitrate =
        TrackBitrate(
            declaredAverageBps = format.averageBitrate.takeIf { it != Format.NO_VALUE },
            declaredPeakBps = format.peakBitrate.takeIf { it != Format.NO_VALUE },
        )

    /**
     * @param outputEncoding the `C.ENCODING_*` the audio output was opened with, or null before it opened.
     * @param outputChannelMask the `AudioFormat.CHANNEL_OUT_*` mask it was opened with, or null before it opened.
     * @param deviceChannels the most channels its device takes, or null when the system doesn't say. Decoded sound with
     *   more channels than that is mixed down by the system, so that is what reaches the speakers.
     * @param mixedByVelvet whether Velvet mixed the decoded sound down to stereo before the output ([StereoMix]).
     */
    fun audio(
        format: Format,
        outputEncoding: Int?,
        decoderName: String?,
        outputChannelMask: Int? = null,
        deviceChannels: Int? = null,
        mixedByVelvet: Boolean = false,
    ): AudioDiagnostics {
        val decoded = outputEncoding != null && !passesThrough(outputEncoding)
        val (reaching, mixedDownBy) =
            reachingDevice(outputChannelMask?.takeIf { decoded }?.let(Integer::bitCount), deviceChannels, mixedByVelvet)
        return AudioDiagnostics(
            codec =
                audioCodecNames[format.sampleMimeType]
                    ?: TrackLabeler.audioCodecName(format.sampleMimeType)
                    ?: "Unknown",
            channels = format.channelCount.takeIf { it != Format.NO_VALUE },
            sampleRateHz = format.sampleRate.takeIf { it != Format.NO_VALUE },
            isPassthrough = outputEncoding != null && !decoded,
            outputEncoding = outputEncoding?.let { outputEncodingNames[it] ?: "Encoding $it" },
            decoderName = decoderName,
            outputChannels = reaching,
            mixedDownBy = mixedDownBy,
            bitrate = declaredBitrate(format),
        )
    }

    /**
     * How many channels of decoded sound the output was opened with ([sent], null for none) reach a device that takes
     * [deviceChannels], and who mixed them down: Velvet before the output, or the system after it.
     */
    private fun reachingDevice(sent: Int?, deviceChannels: Int?, mixedByVelvet: Boolean): Pair<Int?, Downmixer?> {
        val systemMixes = sent != null && deviceChannels != null && deviceChannels in 1 until sent
        val by =
            when {
                sent != null && mixedByVelvet -> Downmixer.VELVET
                systemMixes -> Downmixer.SYSTEM
                else -> null
            }
        return (if (systemMixes) deviceChannels else sent) to by
    }

    private fun videoCodecName(format: Format, dolbyVision: DolbyVisionStream?): String =
        when {
            dolbyVision != null -> dolbyVisionBaseCodecs.getValue(dolbyVision.baseCodec)
            format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
            else -> videoCodecNames[format.sampleMimeType] ?: format.sampleMimeType.orEmpty().substringAfter('/')
        }

    private fun hdrOf(format: Format): HdrFormat? =
        when (format.colorInfo?.colorTransfer) {
            C.COLOR_TRANSFER_ST2084 -> HdrFormat.HDR10
            C.COLOR_TRANSFER_HLG -> HdrFormat.HLG
            else -> null
        }

    // Profile 8 has three flavours named by what the base layer is: 8.1 HDR10 (PQ), 8.2 SDR, 8.4 HLG.
    private val profile8ByTransfer = mapOf(C.COLOR_TRANSFER_ST2084 to "8.1", C.COLOR_TRANSFER_HLG to "8.4")

    private fun dolbyVisionProfile(profile: Int, format: Format): String {
        val transfer = format.colorInfo?.colorTransfer
        return when {
            profile != DOLBY_VISION_PROFILE_8 -> profile.toString()
            transfer == null -> "8"
            else -> profile8ByTransfer[transfer] ?: "8.2"
        }
    }

    private const val DOLBY_VISION_PROFILE_8 = 8
}
