package codes.afk.velvet.core.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import androidx.media3.exoplayer.audio.MediaCodecAudioRenderer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer
import androidx.media3.exoplayer.video.MediaCodecVideoRenderer
import androidx.media3.exoplayer.video.VideoRendererEventListener
import codes.afk.velvet.core.common.Logger
import java.util.ArrayList

private const val US_PER_MS = 1_000L

/**
 * How far the viewer has moved the sound and the subtitles against the picture, and how the sound is shaped. The
 * controller sets it, the renderers and the sink built by [TunedRenderersFactory] read it; the controller lives on the
 * main thread, but the renderers and the sink's processors run on the playback thread, so the values are volatile.
 */
internal class PlaybackTuning {
    @Volatile var audioDelayUs: Long = 0

    @Volatile var subtitleDelayUs: Long = 0

    /** Loud scenes evened out ([SoundShaper]). */
    @Volatile var nightMode: Boolean = false

    /** Voices raised over music and effects ([SoundShaper]). */
    @Volatile var dialogueBoost: Boolean = false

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
 * The sink's processors: Velvet's [SoundShapingProcessor], then Media3's speed ([SonicAudioProcessor]), which takes
 * 16-bit and float alike. Media3's default chain (`DefaultAudioSink.DefaultAudioProcessorChain`) also has its silence
 * skipping, which Velvet never turns on and which refuses float when it is configured, on or off: Velvet's mix down
 * writes float, so it is left out, and the rest is the default chain's.
 */
@OptIn(UnstableApi::class)
internal class SoundChain(
    shaping: SoundShapingProcessor,
    private val speed: SonicAudioProcessor = SonicAudioProcessor(),
) : AudioProcessorChain {
    private val processors: Array<AudioProcessor> = arrayOf(shaping, speed)

    override fun getAudioProcessors(): Array<AudioProcessor> = processors

    override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters {
        speed.setSpeed(playbackParameters.speed)
        speed.setPitch(playbackParameters.pitch)
        return playbackParameters
    }

    override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean = false

    override fun getMediaDuration(playoutDuration: Long): Long =
        if (speed.isActive) speed.getMediaDuration(playoutDuration) else playoutDuration

    override fun getSkippedOutputFrameCount(): Long = 0
}

/**
 * The default renderers, with the sound and the subtitles moved by [tuning], the device's audio renderer replaced by
 * [DeviceAudioRenderer] (which says when the device decodes a Dolby stream itself) and the video renderer by
 * [VideoRenderer], which plays a Dolby Vision stream the device can't decode as its HDR10 base layer. The sound Velvet
 * decodes is shaped by night mode and dialogue boost, and mixed down to stereo when the output needs it and [stereo]
 * says so ([SoundShapingProcessor], [StereoFollowingSink]), before Media3's speed.
 */
@OptIn(UnstableApi::class)
internal class TunedRenderersFactory(
    context: Context,
    private val tuning: PlaybackTuning,
    private val logger: Logger,
    private val stereo: StereoMix,
) : DefaultRenderersFactory(context) {
    // Built as Media3's own is (DefaultRenderersFactory.buildAudioSink), with Velvet's chain. Float output stays as
    // Media3 sets it, off: with it on the sink skips every processor for float and 24-bit sound (DefaultAudioSink.
    // configure), and Media3's decoders would then hand it float, so night mode, dialogue boost, the mix down and speed
    // would all be gone. Velvet's mix down writes float itself, which the sink opens its output with.
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink =
        DelayedAudioSink(
            StereoFollowingSink(
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
                    .setAudioProcessorChain(SoundChain(SoundShapingProcessor(tuning, stereo)))
                    .build(),
                stereo,
                SystemOutput(context),
                logger,
            ),
            tuning,
        )

    override fun buildAudioRenderers(
        context: Context,
        extensionRendererMode: Int,
        mediaCodecSelector: MediaCodecSelector,
        enableDecoderFallback: Boolean,
        audioSink: AudioSink,
        eventHandler: Handler,
        eventListener: AudioRendererEventListener,
        out: ArrayList<Renderer>,
    ) {
        val before = out.size
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            audioSink,
            eventHandler,
            eventListener,
            out,
        )
        val device = (before until out.size).firstOrNull { out[it] is MediaCodecAudioRenderer } ?: return
        val parts =
            DeviceAudioRenderer.Parts(
                context,
                getCodecAdapterFactory(),
                mediaCodecSelector,
                enableDecoderFallback,
                eventHandler,
                eventListener,
            )
        out[device] = DeviceAudioRenderer(parts, audioSink, stereo)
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
