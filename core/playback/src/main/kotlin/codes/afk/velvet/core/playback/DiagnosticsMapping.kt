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

/** Whether [decoderName] is the device's own Dolby decoder (`c2.dolby.eac3.decoder`, `OMX.dolby.ac3.decoder`). */
internal fun isDolbyDecoder(decoderName: String?): Boolean = decoderName?.contains(".dolby.", ignoreCase = true) == true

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
     * @param mixedByVelvet whether Velvet mixed the decoded sound down before the output ([MixDown]).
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
        val mask = outputChannelMask?.takeIf { decoded }
        val sent = mask?.let(Integer::bitCount)
        val bed = format.channelCount.takeIf { it != Format.NO_VALUE }
        val (reaching, mixedDownBy) =
            reachingDevice(
                sent,
                deviceChannels,
                mixedByVelvet,
                systemProcesses = decoded && isDolbyDecoder(decoderName),
            )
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
            outputLayout = mask?.let(::speakerLayout),
            widerThanTrack = sent != null && bed != null && sent > bed,
            bitrate = declaredBitrate(format),
        )
    }

    /**
     * How many channels of decoded sound the output was opened with ([sent], null for none) reach a device that takes
     * [deviceChannels], and who mixed them down: Velvet before the output, the system after it, or the system's own
     * processing when it plays what the device's own decoder gives it ([systemProcesses]), which takes every channel.
     */
    private fun reachingDevice(
        sent: Int?,
        deviceChannels: Int?,
        mixedByVelvet: Boolean,
        systemProcesses: Boolean,
    ): Pair<Int?, Downmixer?> {
        val fewer = sent != null && deviceChannels != null && deviceChannels in 1 until sent
        val by =
            when {
                sent != null && mixedByVelvet -> Downmixer.VELVET
                fewer && systemProcesses -> Downmixer.SYSTEM_PROCESSING
                fewer -> Downmixer.SYSTEM
                else -> null
            }
        return (if (by == Downmixer.SYSTEM) deviceChannels else sent) to by
    }

    /**
     * The speakers an output's `AudioFormat.CHANNEL_OUT_*` [mask] names: "mono", "stereo", or the channels at the
     * listener's height, the low-frequency ones and those above, "5.1", "7.1", "5.1.4", "7.1.2", "7.1.4". Pure.
     */
    internal fun speakerLayout(mask: Int): String {
        val heights = Integer.bitCount(mask and HEIGHT_CHANNELS)
        val lfe = Integer.bitCount(mask and LFE_CHANNELS)
        val level = Integer.bitCount(mask) - heights - lfe
        return when {
            heights == 0 && lfe == 0 && level == 1 -> "mono"
            heights == 0 && lfe == 0 && level == 2 -> "stereo"
            heights == 0 -> "$level.$lfe"
            else -> "$level.$lfe.$heights"
        }
    }

    // `AudioFormat.CHANNEL_OUT_LOW_FREQUENCY` and `CHANNEL_OUT_LOW_FREQUENCY_2`, and the nine `CHANNEL_OUT_TOP_*`
    // channels (top centre 0x2000 to top side right 0x200000), written out: the API 32 names would be inlined on older
    // systems.
    private const val LFE_CHANNELS = 0x20 or 0x2000000
    private const val HEIGHT_CHANNELS = 0x3FE000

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
