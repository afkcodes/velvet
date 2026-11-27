package codes.afk.velvet.core.playback

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Velvet's own shaping of decoded sound, in one chain: dialogue boost ([DialogueBoost]), then night mode's compressor
 * ([NightCompressor]), then one peak limiter for both ([LookAheadLimiter]) at -1 dBFS, so nothing either does ever
 * clips. Pure Kotlin over interleaved float samples (full scale is 1) of [channels] channels at [sampleRate].
 *
 * Night mode and dialogue boost can be turned on and off at any moment: each comes in and goes out over 50 ms, so a
 * change is never a click. With both off, and the limiter at rest, the samples come out untouched, bit for bit. The
 * sound always comes out [latencyFrames] later than it goes in (4 ms, what the limiter looks ahead), on or off, so
 * turning either on or off never moves the sound in time.
 */
internal class SoundShaper(sampleRate: Int, private val channels: Int) {
    private val boost = DialogueBoost(sampleRate, channels)
    private val compressor = NightCompressor(sampleRate)
    private val limiter = LookAheadLimiter(framesIn(LOOKAHEAD_S, sampleRate), sampleRate)
    private val night = Ramp(framesIn(RAMP_S, sampleRate))
    private val dialogue = Ramp(framesIn(RAMP_S, sampleRate))
    private val delayed = FloatArray(limiter.lookahead * channels)
    private var slot = 0
    private val frame = FloatArray(channels)

    /** Both are off and nothing is left of them: frames only pass through the delay. */
    private var resting = true

    /** How many frames later the sound comes out than it goes in. */
    val latencyFrames: Int
        get() = limiter.lookahead

    /** Shapes the first [frames] frames of [samples] in place, as [nightMode] and [dialogueBoost] say now. */
    fun process(samples: FloatArray, frames: Int, nightMode: Boolean, dialogueBoost: Boolean) {
        val wanted = nightMode || dialogueBoost
        for (index in 0 until frames) {
            val at = index * channels
            if (resting && !wanted) passThrough(samples, at) else shape(samples, at, nightMode, dialogueBoost)
        }
    }

    private fun passThrough(samples: FloatArray, at: Int) {
        val base = slot * channels
        for (c in 0 until channels) {
            val leaving = delayed[base + c]
            delayed[base + c] = samples[at + c]
            samples[at + c] = leaving
        }
        slot = (slot + 1) % limiter.lookahead
    }

    private fun shape(samples: FloatArray, at: Int, nightMode: Boolean, dialogueBoost: Boolean) {
        night.step(nightMode)
        dialogue.step(dialogueBoost)
        for (c in 0 until channels) frame[c] = samples[at + c]
        boost.apply(frame, dialogue.value)
        val gain = compressor.gain(peakOf(frame), night.value)
        for (c in 0 until channels) frame[c] *= gain
        // The ceiling comes down from full scale to -1 dBFS as either comes on, and goes back up as both go off.
        val ceiling = 1f - max(night.value, dialogue.value) * (1f - CEILING)
        val peak = peakOf(frame)
        val limit = limiter.next(if (peak > ceiling) ceiling / peak else 1f)
        val base = slot * channels
        for (c in 0 until channels) {
            val leaving = delayed[base + c]
            delayed[base + c] = frame[c]
            // The limiter keeps every sample under the ceiling; the clamp only catches a float's last bit of rounding.
            samples[at + c] = (leaving * limit).coerceIn(-1f, 1f)
        }
        slot = (slot + 1) % limiter.lookahead
        resting = night.value == 0f && dialogue.value == 0f && limiter.isIdle
        if (resting) {
            boost.reset()
            compressor.reset()
        }
    }

    private fun peakOf(frame: FloatArray): Float {
        var peak = 0f
        for (sample in frame) peak = max(peak, abs(sample))
        return peak
    }

    internal companion object {
        /** How long night mode and dialogue boost take to come in and go out. */
        const val RAMP_S = .05

        /** How far ahead the limiter looks, which is also how late the sound comes out. */
        const val LOOKAHEAD_S = .004

        /** The limiter's ceiling, -1 dBFS. */
        val CEILING = gainOf(-1f)

        fun framesIn(seconds: Double, sampleRate: Int): Int = (seconds * sampleRate).roundToInt().coerceAtLeast(1)
    }
}
