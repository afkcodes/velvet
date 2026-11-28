package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessingPipeline
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ChannelMappingAudioProcessor
import androidx.media3.exoplayer.audio.TrimmingAudioProcessor
import com.google.common.collect.ImmutableList
import java.nio.ByteBuffer

/**
 * Moves decoded sound through Velvet's processors into the sink underneath ([inner]): Media3's trimming of the
 * encoder's delay and padding and its channel mapping, as the inner sink would have run them, then Velvet's shaping
 * ([SoundShapingProcessor]), then the speed ([Stretch]) away from normal speed. Each piece goes to [inner] with the
 * inner sink's time for it ([SpeedTimeline]); a piece the inner sink doesn't take all of is held, and nothing more
 * moves, until it does.
 */
@OptIn(UnstableApi::class)
internal class StageFlow(private val inner: AudioSink, tuning: PlaybackTuning, mix: MixDown) {
    private val trimming = TrimmingAudioProcessor()
    private val mapping = ChannelMappingAudioProcessor()
    private val shaping =
        AudioProcessingPipeline(ImmutableList.of(trimming, mapping, SoundShapingProcessor(tuning, mix)))
    private var out: ByteBuffer? = null
    private var outTimeUs = 0L
    private var frameBytes = 1
    private var ending = false

    /** The speed change, and the film's time against the inner sink's. */
    val stretch = Stretch()

    /** How many frames Media3's trimming has dropped since it was last reset. */
    val trimmedFrames: Long
        get() = trimming.trimmedFrameCount

    /** Whether a piece is waiting for the inner sink to take it. */
    val holdsOutput: Boolean
        get() = out != null

    /**
     * Configures the processors for [config], to apply at the next [restart] (what they hold until then goes out as
     * configured before), and says what comes out of them.
     */
    fun configure(config: AudioSink.AudioSinkConfig): AudioProcessor.AudioFormat {
        val format = config.format
        trimming.setTrimFrameCount(format.encoderDelay, format.encoderPadding)
        mapping.setChannelMap(config.outputChannelMapping)
        return try {
            shaping.configure(AudioProcessor.AudioFormat(format)).also(stretch::configure)
        } catch (e: AudioProcessor.UnhandledAudioFormatException) {
            throw AudioSink.ConfigurationException(e, format)
        }
    }

    /** Everything starts afresh, at [params]: a flush, a configuration taking over, a jump. */
    fun restart(params: PlaybackParameters) {
        shaping.flush(AudioProcessor.StreamMetadata.DEFAULT)
        stretch.restart(params)
        frameBytes = shaping.outputAudioFormat.bytesPerFrame
        out = null
        ending = false
    }

    /**
     * Moves sound until [source] (when there is one) is all in and nothing more comes out; true then, false when the
     * inner sink is full.
     */
    fun pump(source: ByteBuffer?): Boolean {
        var moving = true
        while (moving) moving = handOver() && (produce() || queue(source))
        return out == null
    }

    /** A flush (a seek): the timeline and the trimming's count start again, with the inner sink's clock. */
    fun flush() {
        stretch.timeline.reset()
        trimming.resetTrimmedFrameCount()
    }

    /** The end of the stream: everything held goes into the inner sink. True once it all has. */
    fun finish(): Boolean {
        if (!ending) shaping.queueEndOfStream()
        ending = true
        return pump(source = null)
    }

    /** A new speed: what the speed change holds goes out at the old one first, then a new run. True once it has. */
    fun changeSpeed(params: PlaybackParameters, sampleRate: Int): Boolean {
        val emptied = pump(source = null) && (!stretch.active || stretch.ending || stretch.end()) && pump(source = null)
        if (emptied) {
            stretch.restart(params)
            stretch.timeline.startWhereEnded(sampleRate)
        }
        return emptied
    }

    fun reset() {
        shaping.reset()
        stretch.reset()
        out = null
        ending = false
    }

    // Takes the next piece for the inner sink, or moves shaped sound into the speed change; false when nothing moved.
    private fun produce(): Boolean =
        if (!stretch.active) {
            emit(shaping.output, entering = true)
        } else {
            emit(stretch.output, entering = false) ||
                !stretch.ending &&
                    (stretch.take(shaping.output, frameBytes) || ending && shaping.isEnded && stretch.end())
        }

    private fun emit(buffer: ByteBuffer, entering: Boolean): Boolean {
        val frames = buffer.remaining() / frameBytes
        if (frames > 0) {
            if (entering) stretch.timeline.entered(frames)
            out = buffer
            outTimeUs = stretch.timeline.nextInnerUs
            stretch.timeline.left(frames)
        }
        return frames > 0
    }

    private fun handOver(): Boolean {
        val piece = out
        val taken = piece == null || inner.handleBuffer(piece, outTimeUs, 1)
        if (taken) out = null
        return taken
    }

    private fun queue(source: ByteBuffer?): Boolean {
        val queued = source != null && source.hasRemaining()
        if (queued) {
            val before = source.remaining()
            shaping.queueInput(source)
            check(source.remaining() < before) { "The shaping took none of the sound" }
        }
        return queued
    }
}

/**
 * The speed away from normal: Media3's Sonic on float, the time-stretch Android's own AudioTrack speed runs
 * (AudioFlinger uses the same Sonic library), here before the output so it works on every output and in tests. At
 * normal speed it is passed by. Its [timeline] maps the inner sink's clock back to the film's.
 */
@OptIn(UnstableApi::class)
internal class Stretch {
    private val sonic = SonicAudioProcessor()
    private val measure: (Long) -> Long = { if (active) sonic.getMediaDuration(it) else it }

    /** The film's time against the inner sink's. */
    val timeline = SpeedTimeline()

    /** Whether it changes the speed now; when not, sound passes it by. */
    var active = false
        private set

    /** Whether the end of what it holds has gone in: it takes nothing more until it [restart]s. */
    var ending = false
        private set

    /** What it gives out now. */
    val output: ByteBuffer
        get() = sonic.output

    fun configure(format: AudioProcessor.AudioFormat) {
        sonic.configure(format)
    }

    /** Starts afresh at [params]. */
    fun restart(params: PlaybackParameters) {
        sonic.setSpeed(params.speed)
        sonic.setPitch(params.pitch)
        sonic.flush(AudioProcessor.StreamMetadata.DEFAULT)
        active = sonic.isActive
        ending = false
    }

    /** Takes all of [shaped] in (frames of [frameBytes]) when there is any; true when there was. */
    fun take(shaped: ByteBuffer, frameBytes: Int): Boolean {
        val frames = shaped.remaining() / frameBytes
        if (frames > 0) {
            timeline.entered(frames)
            sonic.queueInput(shaped)
        }
        return frames > 0
    }

    /** Lets out all it holds; true, as it always can. */
    fun end(): Boolean {
        sonic.queueEndOfStream()
        ending = true
        return true
    }

    /** The film's time for the inner sink's [innerUs]. */
    fun mediaUsAt(innerUs: Long): Long = timeline.mediaUsAt(innerUs, measure)

    fun reset() {
        sonic.reset()
        timeline.reset()
        active = false
        ending = false
    }
}
