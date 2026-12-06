package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import codes.afk.velvet.core.common.Logger
import java.nio.ByteBuffer

/**
 * What [ShapingSink] does, behind its face: decoded sound goes through Velvet's stage ([DecodedStream], [StageFlow])
 * into [inner]; a bitstream goes straight to [inner]. A new configuration while sound is in the stage waits for the
 * next buffer (or the end of the stream): what the stage holds goes out first, in the old format, then the inner sink
 * is configured, as Media3's sink drains its processors before it configures again. What would make the inner sink
 * refuse it is checked at once ([StagePlan.checkTakenBy]). The speed is the stage's for decoded sound; the inner sink
 * plays at its own pace.
 */
@OptIn(UnstableApi::class)
internal class SoundStage(
    private val inner: AudioSink,
    tuning: PlaybackTuning,
    mix: MixDown,
    private val logger: Logger,
    private val routes: SoundRoutes,
) {
    private val flow = StageFlow(inner, tuning, mix)
    private val stream = DecodedStream(inner, flow)
    private var plan: StagePlan? = null
    private var next: StagePlan? = null
    private var params = PlaybackParameters.DEFAULT

    private val decoded: Boolean
        get() = plan?.decoded == true

    /** Whether sound of the decoded stream is in the stage, not yet in the inner sink. */
    val holdsSound: Boolean
        get() = decoded && stream.holdsSound

    /** The speed the sink plays at: the stage's for decoded sound, the inner sink's for a bitstream. */
    val playbackParameters: PlaybackParameters
        get() = if (plan?.decoded == false) inner.playbackParameters else params

    fun configure(config: AudioSink.AudioSinkConfig) {
        val plan = StagePlan.of(config, flow, logger, routes)
        if (holdsSound) {
            plan.checkTakenBy(inner)
            next = plan
        } else {
            inner.configure(plan.inner)
            next = null
            apply(plan)
        }
    }

    fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean =
        configureNext() &&
            if (decoded) {
                stream.take(buffer, presentationTimeUs, params)
            } else {
                inner.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
            }

    fun playToEndOfStream() {
        if (configureNext() && (!decoded || stream.finish())) inner.playToEndOfStream()
    }

    fun handleDiscontinuity() {
        if (decoded) stream.discontinuityAnnounced = true else inner.handleDiscontinuity()
    }

    /** The film's time for the inner sink's position [innerUs]. */
    fun positionUs(innerUs: Long): Long {
        val mapped = decoded && innerUs != AudioSink.CURRENT_POSITION_NOT_SET && !flow.stretch.timeline.isEmpty
        return if (mapped) flow.stretch.mediaUsAt(innerUs) else innerUs
    }

    fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        params =
            PlaybackParameters(
                playbackParameters.speed.coerceIn(
                    DefaultAudioSink.MIN_PLAYBACK_SPEED,
                    DefaultAudioSink.MAX_PLAYBACK_SPEED,
                ),
                playbackParameters.pitch.coerceIn(DefaultAudioSink.MIN_PITCH, DefaultAudioSink.MAX_PITCH),
            )
        if (plan?.decoded == false) inner.playbackParameters = playbackParameters
    }

    /** A flush (a seek): what the stage holds is dropped, and a configuration waiting takes over now. */
    fun flush() {
        next?.let(::take) ?: plan?.let(::apply)
        flow.flush()
    }

    fun reset() {
        flow.reset()
        plan = null
        next = null
    }

    private fun configureNext(): Boolean {
        val pending = next
        val ready = pending == null || stream.finish()
        if (pending != null && ready) take(pending)
        return ready
    }

    // The configuration waiting for the drain, which was checked when it came.
    private fun take(pending: StagePlan) {
        try {
            inner.configure(pending.inner)
        } catch (e: AudioSink.ConfigurationException) {
            throw IllegalStateException("The output refused a configuration it took when checked", e)
        }
        next = null
        apply(pending)
    }

    private fun apply(plan: StagePlan) {
        this.plan = plan
        val innerParams = if (plan.decoded) PlaybackParameters.DEFAULT else params
        if (inner.playbackParameters != innerParams) inner.playbackParameters = innerParams
        if (plan.decoded) stream.restart(plan.sampleRate, plan.inputFrameBytes, params)
    }
}

/**
 * What the sink is configured for: [decoded] sound (linear PCM of any encoding, which reaches the inner sink as float
 * in the layout the shaping gives) or a bitstream, passed through as it is; and what [inner] sink is configured with.
 */
@OptIn(UnstableApi::class)
internal class StagePlan
private constructor(val decoded: Boolean, val inner: AudioSink.AudioSinkConfig, val inputFrameBytes: Int) {
    val sampleRate: Int
        get() = inner.format.sampleRate

    /**
     * Throws now what [sink] would throw when configured with this after the drain, as it would check it: a layout its
     * output has no channel mask for, a bitstream it can't pass through.
     */
    fun checkTakenBy(sink: AudioSink) {
        val format = inner.format
        val takes =
            if (decoded) Util.getAudioTrackChannelConfig(format) != AudioFormat.CHANNEL_INVALID
            else sink.supportsFormat(format)
        if (!takes) throw AudioSink.ConfigurationException("The output can't take $format", format)
    }

    internal companion object {
        private const val BITS_PER_BYTE = 8
        private const val TAG = "Sound"

        /**
         * The plan for [config]: decoded sound configures [flow]'s processors (applied when the plan is), and says on
         * [logger] what the decoder gives and how it leaves ([routes]).
         */
        fun of(config: AudioSink.AudioSinkConfig, flow: StageFlow, logger: Logger, routes: SoundRoutes): StagePlan =
            if (isDecoded(config.format)) {
                decoded(config, flow, logger, routes)
            } else {
                StagePlan(false, config, C.LENGTH_UNSET)
            }

        /**
         * What the inner sink is asked about for [format]: decoded sound of any encoding reaches it as float, exactly.
         */
        fun reaching(format: Format): Format =
            if (isDecoded(format)) format.buildUpon().setPcmEncoding(C.ENCODING_PCM_FLOAT).build() else format

        private fun isDecoded(format: Format): Boolean =
            format.sampleMimeType == MimeTypes.AUDIO_RAW && Util.isEncodingLinearPcm(format.pcmEncoding)

        private fun decoded(
            config: AudioSink.AudioSinkConfig,
            flow: StageFlow,
            logger: Logger,
            routes: SoundRoutes,
        ): StagePlan {
            val format = config.format
            val channels = flow.configure(config).channelCount
            val inputFrameBytes = Util.getPcmFrameSize(format.pcmEncoding, format.channelCount)
            // What the decoder gives and how it leaves, for the device's measurements: in as the decoder gives it
            // (float from FFmpeg and a Codec2 decoder, 16 bits from an OMX one), out as the layout's route takes it.
            val route = routes.routeFor(stageChannelMask(format, channels), format.sampleRate)
            logger.debug(
                TAG,
                "decoded sound comes as ${depthOf(format.pcmEncoding)}, ${format.channelCount} ch at " +
                    "${format.sampleRate} Hz, and goes out as ${depthOf(route.encoding)}, $channels ch, " +
                    route.why.words,
            )
            return StagePlan(true, innerConfig(config, channels, inputFrameBytes), inputFrameBytes)
        }

        // Float in the layout the shaping gives (the channel mapping, the trimming applied already), with a buffer
        // override the renderer asked for as long in frames.
        @Suppress("DEPRECATION") // Media3 deprecates the override for its callers but still opens the output with it.
        private fun innerConfig(
            config: AudioSink.AudioSinkConfig,
            channels: Int,
            inputFrameBytes: Int,
        ): AudioSink.AudioSinkConfig {
            val format = config.format
            val innerFormat =
                format
                    .buildUpon()
                    .setPcmEncoding(C.ENCODING_PCM_FLOAT)
                    .setChannelCount(channels)
                    .setChannelMask(if (channels == format.channelCount) format.channelMask else Format.NO_VALUE)
                    .setEncoderDelay(0)
                    .setEncoderPadding(0)
                    .build()
            val frames = config.preferredBufferSizeOverride / inputFrameBytes
            return AudioSink.AudioSinkConfig.Builder(innerFormat)
                .setPreferredBufferSizeOverride(frames * Util.getPcmFrameSize(C.ENCODING_PCM_FLOAT, channels))
                .setTimeline(config.timeline)
                .setMediaPeriodId(config.mediaPeriodId)
                .build()
        }

        private fun depthOf(encoding: Int): String =
            if (encoding == C.ENCODING_PCM_FLOAT) "float" else "${Util.getByteDepth(encoding) * BITS_PER_BYTE}-bit"
    }
}
