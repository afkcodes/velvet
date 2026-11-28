package codes.afk.velvet.core.playback

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Velvet's own shaping of decoded sound, in one chain: dialogue boost ([DialogueBoost], on the whole layout, where the
 * centre is), then night mode's compressor ([NightCompressor]), then the mix down to stereo when there is one
 * ([downmix]), then one peak limiter for all of them ([LookAheadLimiter]) at -1 dBFS, so nothing any of them does ever
 * clips. Pure Kotlin over interleaved float samples (full scale is 1) of [channels] channels at [sampleRate]; what
 * comes out has [outputChannels].
 *
 * Night mode and dialogue boost can be turned on and off at any moment: each comes in and goes out over 50 ms, so a
 * change is never a click. With both off, no mix down, and the limiter at rest, the samples come out untouched, bit for
 * bit. A mix down never rests: its limiter always stands at -1 dBFS, and acts only when the sum comes near full scale.
 * The sound always comes out [latencyFrames] later than it goes in (4 ms, what the limiter looks ahead), on or off, so
 * turning either on or off never moves the sound in time.
 */
internal class SoundShaper(sampleRate: Int, private val channels: Int, private val downmix: StereoDownmix? = null) {
    private val boost = DialogueBoost(sampleRate, channels)
    private val compressor = NightCompressor(sampleRate)
    private val limiter = LookAheadLimiter(framesIn(LOOKAHEAD_S, sampleRate), sampleRate)
    private val night = Ramp(framesIn(RAMP_S, sampleRate))
    private val dialogue = Ramp(framesIn(RAMP_S, sampleRate))

    /** How many channels come out: two when it mixes down, else as many as go in. */
    val outputChannels: Int = if (downmix == null) channels else StereoDownmix.STEREO

    private val delayed = FloatArray(limiter.lookahead * outputChannels)
    private var slot = 0
    private val frame = FloatArray(channels)
    private val mixed = FloatArray(StereoDownmix.STEREO)

    /** Both are off and nothing is left of them: frames only pass through the delay. Never while mixing down. */
    private var resting = downmix == null

    /** How many frames later the sound comes out than it goes in. */
    val latencyFrames: Int
        get() = limiter.lookahead

    /**
     * Shapes the first [frames] frames of [samples] in place, as [nightMode] and [dialogueBoost] say now. Frame `i` is
     * read from `i * channels` and written to `i * outputChannels`, so a mix down never writes over a frame not yet
     * read.
     */
    fun process(samples: FloatArray, frames: Int, nightMode: Boolean, dialogueBoost: Boolean) {
        val wanted = nightMode || dialogueBoost
        for (index in 0 until frames) {
            if (resting && !wanted) passThrough(samples, index * channels)
            else shape(samples, index, nightMode, dialogueBoost)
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

    private fun shape(samples: FloatArray, index: Int, nightMode: Boolean, dialogueBoost: Boolean) {
        night.step(nightMode)
        dialogue.step(dialogueBoost)
        val at = index * channels
        for (c in 0 until channels) frame[c] = samples[at + c]
        boost.apply(frame, dialogue.value)
        val gain = compressor.gain(peakOf(frame, channels), night.value)
        for (c in 0 until channels) frame[c] *= gain
        val out =
            downmix?.let {
                it.mix(frame, mixed)
                mixed
            } ?: frame
        limit(out, samples, index * outputChannels)
        resting = downmix == null && night.value == 0f && dialogue.value == 0f && limiter.isIdle
        if (resting) {
            boost.reset()
            compressor.reset()
        }
    }

    // Holds [out] back by the look-ahead and writes the frame leaving to [samples] at [to], limited to the ceiling.
    private fun limit(out: FloatArray, samples: FloatArray, to: Int) {
        val ceiling = ceiling()
        val peak = peakOf(out, outputChannels)
        val limit = limiter.next(if (peak > ceiling) ceiling / peak else 1f)
        val base = slot * outputChannels
        for (c in 0 until outputChannels) {
            val leaving = delayed[base + c]
            delayed[base + c] = out[c]
            // The limiter keeps every sample under the ceiling; the clamp only catches a float's last bit of rounding.
            samples[to + c] = (leaving * limit).coerceIn(-1f, 1f)
        }
        slot = (slot + 1) % limiter.lookahead
    }

    // A mix down is held at -1 dBFS throughout. Otherwise the ceiling comes down from full scale to -1 dBFS as either
    // comes on, and goes back up as both go off.
    private fun ceiling(): Float =
        if (downmix != null) CEILING else 1f - max(night.value, dialogue.value) * (1f - CEILING)

    private fun peakOf(frame: FloatArray, count: Int): Float {
        var peak = 0f
        for (c in 0 until count) peak = max(peak, abs(frame[c]))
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
