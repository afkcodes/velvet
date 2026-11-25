package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.VideoCodec

// Software decoders play 1080p and below without dropping frames on the phones and TVs Velvet runs on; 4K in software
// is a slideshow (see HardwareFirstSelector), so a codec only a software decoder takes is limited to this height.
private val SOFTWARE_MAX_HEIGHT = Resolution.FullHd.height
private const val WIDESCREEN_WIDTH_NUMERATOR = 16
private const val WIDESCREEN_HEIGHT_DENOMINATOR = 9

/**
 * What the decoders of one codec take: the tallest picture a hardware decoder plays (0 when there is none) and whether
 * a software decoder exists.
 */
internal data class VideoDecoding(val hardwareMaxHeight: Int, val hasSoftware: Boolean) {
    fun decodes(resolution: Resolution): Boolean =
        resolution.height <= maxOf(hardwareMaxHeight, if (hasSoftware) SOFTWARE_MAX_HEIGHT else 0)
}

/**
 * How a Dolby Vision [profile] plays given the device's Dolby Vision [decoders]: as Dolby Vision when a decoder takes
 * it, else as its HEVC base layer (profiles 7 and 8, which `VideoRenderer` plays as HDR10), else not at all (profile 5,
 * which has no base layer).
 *
 * The profile 7 to 8.1 converter (libdovi, `docs/specs/player.md`) changes this one function: once it lands, profile 7
 * is decoded as profile 8, so [decodedAs] maps 7 to 8 and profile 7 plays as Dolby Vision on every device whose decoder
 * takes 8. Nothing else here needs to change.
 */
internal fun dolbyVisionPlayback(profile: DolbyVisionProfile, decoders: List<DolbyVisionDecoder>): DolbyVisionPlayback {
    val decoded = decodedAs(profile)
    return when {
        decoders.any { decoder -> decoder.supports.any { it.profile == decoded.number } } ->
            DolbyVisionPlayback.DolbyVision
        DolbyVisionStream(DolbyVisionStream.BaseCodec.HEVC, profile.number, level = 1).hasHevcBaseLayer ->
            DolbyVisionPlayback.BaseLayer
        else -> DolbyVisionPlayback.None
    }
}

/** The profile the decoder is given for [profile]. Today every profile goes to the decoder as it is. */
private fun decodedAs(profile: DolbyVisionProfile): DolbyVisionProfile = profile

/**
 * What this device does with a release's traits, from what the app already reads: the screen's HDR formats, the Dolby
 * Vision decoders (see [DolbyVisionFallback.decodersOf]) and each codec's decoders. Each is read the first time it is
 * asked, once: the codec list takes tens of milliseconds, so ranking (which runs off the main thread) asks first.
 */
internal class DevicePlaybackCapabilities(
    displayHdr: () -> Set<HdrFormat>,
    dolbyVisionDecoders: () -> List<DolbyVisionDecoder>,
    videoDecoding: (VideoCodec) -> VideoDecoding,
) : PlaybackCapabilities {
    private val displayHdr by lazy(displayHdr)
    private val dolbyVisionDecoders by lazy(dolbyVisionDecoders)
    private val decoding = VideoCodec.entries.associateWith { codec -> lazy { videoDecoding(codec) } }

    override fun dolbyVision(profile: DolbyVisionProfile): DolbyVisionPlayback =
        dolbyVisionPlayback(profile, dolbyVisionDecoders)

    override fun showsHdr(format: DynamicRange): Boolean =
        when (format) {
            DynamicRange.DolbyVision -> HdrFormat.DOLBY_VISION
            DynamicRange.Hdr10Plus -> HdrFormat.HDR10_PLUS
            DynamicRange.Hdr10 -> HdrFormat.HDR10
        } in displayHdr

    override fun decodes(codec: VideoCodec, resolution: Resolution): Boolean =
        decoding.getValue(codec).value.decodes(resolution)
}

/** This device's capabilities, asked of [context]'s display and of the decoders [selector] lists. */
@OptIn(UnstableApi::class)
internal fun deviceCapabilities(
    context: Context,
    selector: MediaCodecSelector = HardwareFirstSelector,
): PlaybackCapabilities =
    DevicePlaybackCapabilities(
        displayHdr = { displayHdrFormats(context) },
        dolbyVisionDecoders = { DolbyVisionFallback.decodersOf(selector) },
        videoDecoding = { codec -> videoDecodingOf(selector, codec) },
    )

private fun mimeOf(codec: VideoCodec): String =
    when (codec) {
        VideoCodec.Avc -> MimeTypes.VIDEO_H264
        VideoCodec.Hevc -> MimeTypes.VIDEO_H265
        VideoCodec.Av1 -> MimeTypes.VIDEO_AV1
    }

@OptIn(UnstableApi::class)
internal fun videoDecodingOf(selector: MediaCodecSelector, codec: VideoCodec): VideoDecoding {
    val decoders =
        selector.getDecoderInfos(
            mimeOf(codec),
            /* requiresSecureDecoder= */ false,
            /* requiresTunnelingDecoder= */ false,
        )
    val (software, hardware) = decoders.partition { it.softwareOnly }
    return VideoDecoding(
        hardwareMaxHeight = hardware.maxOfOrNull(::tallestPlayedBy) ?: 0,
        hasSoftware = software.isNotEmpty(),
    )
}

/** The tallest of the resolutions the decoder takes at a widescreen shape; a decoder that does not say takes any. */
@OptIn(UnstableApi::class)
private fun tallestPlayedBy(decoder: MediaCodecInfo): Int {
    val sizes = decoder.capabilities?.videoCapabilities ?: return Resolution.Uhd.height
    return Resolution.entries
        .map { it.height }
        .firstOrNull { height ->
            sizes.isSizeSupported(height * WIDESCREEN_WIDTH_NUMERATOR / WIDESCREEN_HEIGHT_DENOMINATOR, height)
        } ?: 0
}
