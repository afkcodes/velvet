package codes.afk.velvet.core.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Made-up sound for the shaping's tests: interleaved float frames, full scale 1. */
internal class Signal(val samples: FloatArray, val channels: Int, val rate: Int) {
    val frames: Int
        get() = samples.size / channels

    fun frameOf(seconds: Double): Int = (seconds * rate).toInt()

    /** The loudest sample of [channel] (every channel when null) from [from] to [to] seconds, in dBFS. */
    fun peakDb(from: Double, to: Double, channel: Int? = null): Double =
        dbOf(values(from, to, channel).maxOf { abs(it) }.toDouble())

    /** The root mean square of [channel] (every channel when null) from [from] to [to] seconds, in dB. */
    fun rmsDb(from: Double, to: Double, channel: Int? = null): Double {
        val values = values(from, to, channel)
        return dbOf(sqrt(values.sumOf { it.toDouble() * it } / values.size))
    }

    private fun values(from: Double, to: Double, channel: Int?): List<Float> =
        (frameOf(from) until frameOf(to)).flatMap { frame ->
            (0 until channels).filter { channel == null || it == channel }.map { samples[frame * channels + it] }
        }

    companion object {
        /**
         * [seconds] of a sine at [hz] whose peak is [db] dBFS, on [channels] channels, each scaled by [weight] (-1 puts
         * a channel out of phase).
         */
        fun tone(
            hz: Double,
            db: Double,
            seconds: Double,
            channels: Int,
            rate: Int,
            weight: (Int) -> Float = { 1f },
        ): Signal {
            val amplitude = 10.0.pow(db / 20)
            val frames = (seconds * rate).toInt()
            val samples = FloatArray(frames * channels)
            for (frame in 0 until frames) {
                val value = (amplitude * sin(2 * PI * hz * frame / rate)).toFloat()
                for (c in 0 until channels) samples[frame * channels + c] = value * weight(c)
            }
            return Signal(samples, channels, rate)
        }

        fun dbOf(value: Double): Double = 20 * log10(value.coerceAtLeast(1e-9))
    }
}

/**
 * The shaping of [input], fed as a decoder would, 10 ms at a time, with night mode and dialogue boost as [switches]
 * says at each piece's start (in seconds), mixed into [mix] channels by Velvet when it is set, and drained at the end:
 * every frame that goes in comes out, frame `k` out for frame `k` in.
 */
internal fun shaped(input: Signal, mix: Int? = null, switches: (Double) -> Pair<Boolean, Boolean>): Signal {
    val shaper = SoundShaper(input.rate, input.channels, Downmix.of(input.channels, mix))
    val channels = shaper.outputChannels
    val out = FloatArray(input.frames * channels)
    val chunk = input.rate / 100
    val piece = FloatArray(chunk * input.channels)
    val shapedPiece = FloatArray(maxOf(chunk, shaper.lookahead) * channels)
    var frame = 0
    var written = 0
    while (frame < input.frames) {
        val frames = minOf(chunk, input.frames - frame)
        System.arraycopy(input.samples, frame * input.channels, piece, 0, frames * input.channels)
        val (night, boost) = switches(frame.toDouble() / input.rate)
        val count = shaper.process(piece, frames, shapedPiece, night, boost)
        System.arraycopy(shapedPiece, 0, out, written * channels, count * channels)
        written += count
        frame += frames
    }
    val tail = shaper.drain(shapedPiece)
    System.arraycopy(shapedPiece, 0, out, written * channels, tail * channels)
    check(written + tail == input.frames) { "${input.frames} frames in, ${written + tail} out" }
    return Signal(out, channels, input.rate)
}

/** The shaping of [input] with night mode and dialogue boost as given, throughout. */
internal fun shaped(input: Signal, night: Boolean, boost: Boolean): Signal = shaped(input) { night to boost }

/** [input] mixed down to stereo by Velvet, with night mode and dialogue boost as given, throughout. */
internal fun mixedDown(input: Signal, night: Boolean = false, boost: Boolean = false): Signal =
    shaped(input, mix = Downmix.STEREO) { night to boost }

/** [input], 7.1, folded into 5.1 by Velvet, with night mode and dialogue boost as given, throughout. */
internal fun folded(input: Signal, night: Boolean = false, boost: Boolean = false): Signal =
    shaped(input, mix = Downmix.FIVE_ONE) { night to boost }

/** Every layout and rate the shaping is asked for: mono, stereo, 5.1 and 7.1, at 44.1 and 48 kHz. */
internal val layouts: List<Pair<Int, Int>> =
    listOf(1, 2, 6, 8).flatMap { channels ->
        listOf(44_100, 48_000).map { channels to it }
    }
