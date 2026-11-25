package codes.afk.velvet.core.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import java.util.ArrayList

private const val US_PER_MS = 1_000L

/**
 * How far the viewer has moved the sound and the subtitles against the picture. The controller sets it, the renderers
 * built by [TunedRenderersFactory] read it; both live on the main thread, but a renderer may be asked from the playback
 * thread, so the values are volatile.
 */
internal class PlaybackTuning {
    @Volatile var audioDelayUs: Long = 0

    @Volatile var subtitleDelayUs: Long = 0

    fun setAudioDelayMs(delayMs: Int) {
        audioDelayUs = delayMs * US_PER_MS
    }

    fun setSubtitleDelayMs(delayMs: Int) {
        subtitleDelayUs = delayMs * US_PER_MS
    }
}

/**
 * Delays the sound by telling the player the sound is further along than it is: the picture is shown by the sound's
 * clock, so the sound is then heard later than the picture by [PlaybackTuning.audioDelayUs] (earlier when negative).
 */
@OptIn(UnstableApi::class)
internal class DelayedAudioSink(sink: AudioSink, private val tuning: PlaybackTuning) : ForwardingAudioSink(sink) {
    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val position = super.getCurrentPositionUs(sourceEnded)
        return if (position == AudioSink.CURRENT_POSITION_NOT_SET) position else position + tuning.audioDelayUs
    }
}

/**
 * Delays the subtitles by asking the text renderer for the cues of an earlier moment: a delay of 500 ms shows each cue
 * half a second after it would be shown (earlier when negative).
 */
@OptIn(UnstableApi::class)
internal class DelayedTextRenderer(renderer: Renderer, private val tuning: PlaybackTuning) :
    ForwardingRenderer(renderer) {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        super.render(positionUs - tuning.subtitleDelayUs, elapsedRealtimeUs)
    }
}

/**
 * The default renderers, with the sound and the subtitles moved by [tuning] and the video renderer replaced by
 * [VideoRenderer], which plays a Dolby Vision stream the device can't decode as its HDR10 base layer.
 */
@OptIn(UnstableApi::class)
internal class TunedRenderersFactory(context: Context, private val tuning: PlaybackTuning) :
    DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink? =
        super.buildAudioSink(context, enableFloatOutput, enableAudioTrackPlaybackParams)?.let {
            DelayedAudioSink(it, tuning)
        }

    override fun buildVideoRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        eventHandler: Handler,
        eventListener: VideoRendererEventListener,
        allowedVideoJoiningTimeMs: Long,
        out: ArrayList<Renderer>,
    ) {
        val before = out.size
        super.buildVideoRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            eventHandler,
            eventListener,
            allowedVideoJoiningTimeMs,
            out,
        )
        for (index in before until out.size) {
            if (out[index] is MediaCodecVideoRenderer) {
                out[index] =
                    VideoRenderer.create(
                        context,
                        getCodecAdapterFactory(),
                        mediaCodecSelector,
                        enableDecoderFallback,
                        eventHandler,
                        eventListener,
                        allowedVideoJoiningTimeMs,
                    )
                break
            }
        }
    }

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        val before = out.size
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, out)
        for (index in before until out.size) {
            if (out[index] is TextRenderer) out[index] = DelayedTextRenderer(out[index], tuning)
        }
    }
}
