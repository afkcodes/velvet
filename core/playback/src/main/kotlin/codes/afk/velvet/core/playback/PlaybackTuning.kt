package codes.afk.velvet.core.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.AudioTrackAudioOutputProvider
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

    /** The listening test's: decoded multichannel goes to the system as it is ([mixDownChannels]). */
    @Volatile var handMultichannelToSystem: Boolean = false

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
 * The chain of [ShapingSink]'s inner sink: nothing. The stage hands it float, which its chain never sees, and the speed
 * is the stage's, so the inner sink plays at its own pace.
 */
@OptIn(UnstableApi::class)
internal object NoProcessing : AudioProcessorChain {
    override fun getAudioProcessors(): Array<AudioProcessor> = emptyArray()

    override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters =
        PlaybackParameters.DEFAULT

    override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean = false

    override fun getMediaDuration(playoutDuration: Long): Long = playoutDuration

    override fun getSkippedOutputFrameCount(): Long = 0
}

/**
 * What FFmpeg's renderer sees of the sink: the same sink, which takes no 16-bit sound. Left to itself the renderer has
 * FFmpeg decode AC-3 to 16 bits whenever the sink takes them (`FfmpegAudioRenderer.shouldOutputFloat`: "AC-3 is always
 * 16-bit"), but FFmpeg's AC-3 decoder computes in float and overshoots full scale (Sintel's centre reaches +0.84 dBFS),
 * which 16 bits clip. Told that the sink takes float only, it decodes every codec to float, which reaches the stage as
 * it is ([ShapingSink]).
 */
@OptIn(UnstableApi::class)
internal class FloatDecodingSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    override fun supportsFormat(format: Format): Boolean = !is16Bit(format) && super.supportsFormat(format)

    override fun getFormatSupport(format: Format): Int =
        if (is16Bit(format)) AudioSink.SINK_FORMAT_UNSUPPORTED else super.getFormatSupport(format)

    private fun is16Bit(format: Format) =
        format.sampleMimeType == MimeTypes.AUDIO_RAW && format.pcmEncoding == C.ENCODING_PCM_16BIT
}

/**
 * The default renderers, with the sound and the subtitles moved by [tuning], the device's audio renderer replaced by
 * [DeviceAudioRenderer] (which says when the device decodes a Dolby stream itself) and the video renderer by
 * [VideoRenderer], which plays a Dolby Vision stream the device can't decode as its HDR10 base layer. The sound Velvet
 * decodes stays in float from the decoder to the output: shaped by night mode and dialogue boost, mixed down when the
 * output needs it and [mix] says so, and its speed changed, in [ShapingSink] ([MixFollowingSink] decides the mix), and
 * leaves in the encoding its route takes ([routes]).
 */
@OptIn(UnstableApi::class)
internal class TunedRenderersFactory(
    context: Context,
    private val tuning: PlaybackTuning,
    private val logger: Logger,
    private val mix: MixDown,
    private val routes: SoundRoutes,
) : DefaultRenderersFactory(context) {
    // Media3's sink underneath writes float to the output and does nothing else: its processors would round to 16 bits
    // or be skipped for float (DefaultAudioSink.configure), so Velvet's stage does their work in front of it, speed
    // included, and the sink never changes speed itself (its chain is empty and the stage hands it normal speed). Its
    // output is Media3's own AudioTrack output, opened in the encoding the route takes (RoutedOutputs).
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink =
        DelayedAudioSink(
            MixFollowingSink(
                ShapingSink(
                    DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(true)
                        .setAudioProcessorChain(NoProcessing)
                        .setAudioOutputProvider(
                            RoutedOutputs(AudioTrackAudioOutputProvider.Builder(context).build(), routes)
                        )
                        .build(),
                    tuning,
                    mix,
                    logger,
                    routes,
                ),
                mix,
                OutputChooser(SystemOutput(context), routes, tuning),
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
        // The extensions (FFmpeg) decode to float for the same sink; the device's renderer, replaced below, takes the
        // sink itself, as a device decoder may give 16 bits whatever it is asked.
        super.buildAudioRenderers(
            context,
            extensionRendererMode,
            mediaCodecSelector,
            enableDecoderFallback,
            FloatDecodingSink(audioSink),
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
        out[device] = DeviceAudioRenderer(parts, audioSink, mix)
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
