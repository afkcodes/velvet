package codes.afk.velvet.core.playback

import android.content.Context
import android.media.MediaFormat
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DecoderReuseEvaluation
import androidx.media3.exoplayer.mediacodec.MediaCodecAdapter
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener

/**
 * Media3's video renderer, taught to play a Dolby Vision stream that no Dolby Vision decoder here can play as its HEVC
 * base layer ([DolbyVisionFallback]). The decision is taken from the format, the same way wherever Media3 asks about
 * it: whether the track is supported, which decoders to try, whether a running decoder can go on with a new format, how
 * big the input buffers are and how the decoder is configured (as HEVC, with no Dolby Vision profile). Decoders are
 * still ordered by [selector], which this renderer only asks.
 *
 * Profile 7 that a Dolby Vision decoder here takes as profile 8 arrives already converted, as profile 8
 * ([Profile7TrackOutput]); profile 7 that reaches the renderer was not converted, so it plays its base layer.
 */
@OptIn(UnstableApi::class)
internal class VideoRenderer(builder: Builder, private val selector: MediaCodecSelector) :
    MediaCodecVideoRenderer(builder) {
    // What the device can decode doesn't change while it plays.
    private val dolbyVisionDecoders by lazy { DolbyVisionFallback.decodersOf(selector) }

    /** [format] as the decoder is told about it. */
    internal fun routed(format: Format): Format =
        if (DolbyVisionFallback.route(DolbyVisionStream.of(format), dolbyVisionDecoders) == VideoRoute.AS_IS) format
        else DolbyVisionFallback.asBaseLayer(format)

    // A converted track that goes back to its base layer mid-stream keeps its Dolby Vision codec string but needs the
    // HEVC decoder: compared as routed, the change of decoder shows.
    override fun canReuseCodec(
        codecInfo: MediaCodecInfo,
        oldFormat: Format,
        newFormat: Format,
        isAdaptiveFormatChange: Boolean,
    ): DecoderReuseEvaluation =
        super.canReuseCodec(codecInfo, routed(oldFormat), routed(newFormat), isAdaptiveFormatChange)

    override fun supportsFormat(mediaCodecSelector: MediaCodecSelector, format: Format): Int =
        super.supportsFormat(mediaCodecSelector, routed(format))

    override fun getDecoderInfos(
        mediaCodecSelector: MediaCodecSelector,
        format: Format,
        requiresSecureDecoder: Boolean,
    ): List<MediaCodecInfo> = super.getDecoderInfos(mediaCodecSelector, routed(format), requiresSecureDecoder)

    override fun getCodecMaxValues(
        codecInfo: MediaCodecInfo,
        format: Format,
        streamFormats: Array<Format>,
    ): CodecMaxValues =
        super.getCodecMaxValues(codecInfo, routed(format), Array(streamFormats.size) { routed(streamFormats[it]) })

    override fun getMediaFormat(
        format: Format,
        codecMimeType: String,
        codecMaxValues: CodecMaxValues,
        codecOperatingRate: Float,
        deviceNeedsNoPostProcessWorkaround: Boolean,
        tunnelingAudioSessionId: Int,
    ): MediaFormat =
        super.getMediaFormat(
            routed(format),
            codecMimeType,
            codecMaxValues,
            codecOperatingRate,
            deviceNeedsNoPostProcessWorkaround,
            tunnelingAudioSessionId,
        )

    companion object {
        // What Media3's DefaultRenderersFactory (1.11) gives the renderer it builds and does not let a subclass read.
        private const val MAX_DROPPED_FRAMES_TO_NOTIFY = 50
        private const val LATE_THRESHOLD_TO_DROP_DECODER_INPUT_US = 15_000L
        private const val EARLY_SCHEDULING_THRESHOLD_US = 50_000L

        /** A renderer built as the default factory builds its own, with the device's adapters from [adapters]. */
        @OptIn(ExperimentalApi::class)
        fun create(
            context: Context,
            adapters: MediaCodecAdapter.Factory,
            selector: MediaCodecSelector,
            enableDecoderFallback: Boolean,
            eventHandler: Handler?,
            eventListener: VideoRendererEventListener,
            allowedJoiningTimeMs: Long,
        ): VideoRenderer =
            VideoRenderer(
                Builder(context)
                    .setCodecAdapterFactory(adapters)
                    .setMediaCodecSelector(selector)
                    .setAllowedJoiningTimeMs(allowedJoiningTimeMs)
                    .setEnableDecoderFallback(enableDecoderFallback)
                    .setEventHandler(eventHandler)
                    .setEventListener(eventListener)
                    .setMaxDroppedFramesToNotify(MAX_DROPPED_FRAMES_TO_NOTIFY)
                    .experimentalSetParseAv1SampleDependencies(true)
                    .experimentalSetLateThresholdToDropDecoderInputUs(LATE_THRESHOLD_TO_DROP_DECODER_INPUT_US)
                    .setEarlySchedulingThresholdUs(EARLY_SCHEDULING_THRESHOLD_US),
                selector,
            )
    }
}
