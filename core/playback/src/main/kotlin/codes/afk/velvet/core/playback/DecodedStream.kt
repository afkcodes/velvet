package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * The decoded stream since its last start (a flush, a configuration, a jump): what it took in, where the film's clock
 * is, the speed it plays at; its sound moves through [flow] into [inner].
 *
 * A buffer that doesn't follow on from the last ([FilmClock]) is a jump in the film's time: what came before it goes
 * out first, and the inner sink's clock jumps by as much, so Media3's sink handles it as it handles any jump (it
 * re-syncs and tells the renderer, which the renderer's announcement passes on to it). The timeline starts a run there.
 * The first buffer after a new configuration is checked against where the old stream ended, as Media3's sink checks it.
 */
@OptIn(UnstableApi::class)
internal class DecodedStream(private val inner: AudioSink, private val flow: StageFlow) {
    private val clock = FilmClock()
    private var sampleRate = 1
    private var inputFrameBytes = 1
    private var speed = PlaybackParameters.DEFAULT
    private var started = false
    private var drained = false
    private var input: ByteBuffer? = null

    /** Whether sound of the stream is in the stage, not yet in the inner sink. */
    val holdsSound: Boolean
        get() = flow.holdsOutput || (started && !drained)

    /** The renderer said the next buffer may not follow on. */
    var discontinuityAnnounced: Boolean
        get() = clock.announced
        set(value) {
            clock.announced = value
        }

    /** Starts again, for frames of [inputFrameBytes] at [sampleRate] played at [speed]: nothing is in it. */
    fun restart(sampleRate: Int, inputFrameBytes: Int, speed: PlaybackParameters) {
        flow.restart(speed)
        this.sampleRate = sampleRate
        this.inputFrameBytes = inputFrameBytes
        this.speed = speed
        started = false
        drained = false
        input = null
        clock.announced = false
    }

    /**
     * Takes [buffer] in, from the film's [timeUs], at [speed]: true once all of it is in and all that came out is in
     * the inner sink. A buffer it took in part is offered again as the same buffer, as Media3's sink requires.
     */
    fun take(buffer: ByteBuffer, timeUs: Long, speed: PlaybackParameters): Boolean {
        // As Media3's sink requires of what it is handed: the samples are read in the buffer's order.
        require(buffer.order() == ByteOrder.LITTLE_ENDIAN) { "Decoded sound must come little-endian" }
        val ready = input === buffer || !buffer.hasRemaining() || prepare(timeUs, speed)
        if (ready) input = buffer
        val before = buffer.remaining()
        val done = ready && flow.pump(buffer)
        clock.took(((before - buffer.remaining()) / inputFrameBytes).toLong())
        if (done) input = null
        return done
    }

    /** Everything in the stream goes out into the inner sink: its end, or before a new configuration. */
    fun finish(): Boolean {
        val done = !started || drained || flow.finish()
        if (done && started) {
            drained = true
            flow.stretch.timeline.close()
        }
        return done
    }

    // Before new sound goes in: a new speed applies, and the film's clock is anchored or checked for a jump.
    private fun prepare(timeUs: Long, speed: PlaybackParameters): Boolean =
        (speed == this.speed || changeSpeed(speed)) && follow(timeUs)

    private fun changeSpeed(speed: PlaybackParameters): Boolean {
        val changed = if (started) flow.changeSpeed(speed, sampleRate) else true.also { flow.stretch.restart(speed) }
        if (changed) this.speed = speed
        return changed
    }

    private fun follow(timeUs: Long): Boolean {
        val continuing = !flow.stretch.timeline.isEmpty
        val jumpUs = if (continuing) clock.jumpUs(timeUs, flow.trimmedFrames) else 0L
        val ready = !started || jumpUs == 0L || finish()
        if (ready && (!started || jumpUs != 0L)) start(timeUs, jumpUs)
        if (ready) clock.announced = false
        return ready
    }

    // The film's clock from the first frame now, and a run of the timeline: where the inner sink's next frame will be
    // after a flush, else where its clock goes on from, jumping as the film does.
    private fun start(timeUs: Long, jumpUs: Long) {
        if (started) flow.restart(speed)
        if (jumpUs != 0L && clock.announced) inner.handleDiscontinuity()
        val timeline = flow.stretch.timeline
        timeline.start(if (timeline.isEmpty) timeUs else timeline.nextInnerUs + jumpUs, timeUs, sampleRate)
        clock.anchor(timeUs, sampleRate, flow.trimmedFrames)
        started = true
        drained = false
    }
}

/**
 * Where the film's time of the decoded stream should be now, counted from where it was last anchored, so a buffer that
 * starts elsewhere is known for a jump: over a millisecond when the renderer announced one ([announced]; less is a
 * container's rounding), else over 200 ms, as Media3's sink tells them. The frames Media3 trims take no time, as in its
 * sink.
 */
@OptIn(UnstableApi::class)
internal class FilmClock {
    private var anchorUs = 0L
    private var frames = 0L
    private var trimmedAtAnchor = 0L
    private var sampleRate = 1

    /** The renderer said the next buffer may not follow on. */
    var announced = false

    /** The stream goes on from the film's [timeUs], at [sampleRate], with [trimmed] frames trimmed so far. */
    fun anchor(timeUs: Long, sampleRate: Int, trimmed: Long) {
        anchorUs = timeUs
        frames = 0
        trimmedAtAnchor = trimmed
        this.sampleRate = sampleRate
    }

    /** [frames] more went in. */
    fun took(frames: Long) {
        this.frames += frames
    }

    /** How far a buffer at [timeUs] jumps from where the stream should be ([trimmed] frames trimmed so far); else 0. */
    fun jumpUs(timeUs: Long, trimmed: Long): Long {
        val expectedUs = anchorUs + Util.sampleCountToDurationUs(frames - (trimmed - trimmedAtAnchor), sampleRate)
        val jumpUs = timeUs - expectedUs
        return if (abs(jumpUs) > if (announced) ANNOUNCED_JUMP_US else UNANNOUNCED_JUMP_US) jumpUs else 0L
    }

    internal companion object {
        /** A jump the renderer announces is taken when it is over a millisecond: less is the container's rounding. */
        const val ANNOUNCED_JUMP_US = 1_000L

        /** One it doesn't, when it is over 200 ms, as Media3's sink takes it. */
        const val UNANNOUNCED_JUMP_US = 200_000L
    }
}
