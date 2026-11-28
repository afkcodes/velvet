package codes.afk.velvet.core.playback

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Velvet's own shaping of decoded sound, in one chain: dialogue boost ([DialogueBoost], on the whole layout, where the
 * centre is), then night mode's compressor ([NightCompressor]), then a mix into fewer channels when there is one
 * ([mix]), then one peak limiter for all of them ([LookAheadLimiter]) at -1 dBFS, so nothing any of them does ever
 * clips. Pure Kotlin over interleaved float samples (full scale is 1) of [channels] channels at [sampleRate]; what
 * comes out has [outputChannels].
 *
 * The limiter looks [lookahead] frames (4 ms) ahead, and the shaper holds that many back to do it: frame `k` out is
 * always frame `k` in, never later in the sound, but the first [lookahead] frames after a start come out only once the
 * frames after them have come in, and the last ones only when it is drained ([drain]) at the end. So nothing is ever
 * silent or delayed in the film's time, and nothing is lost at its end.
 *
 * Night mode and dialogue boost can be turned on and off at any moment: each comes in and goes out over 50 ms, so a
 * change is never a click. With both off, no mix, and the limiter at rest, the samples come out untouched, bit for bit.
 * A mix never rests: its limiter always stands at -1 dBFS, and acts only when the sum comes near full scale. A sample
 * over full scale (only a float decoder gives one: a lossy codec's overshoot, which 16-bit would clip) is never passed
 * on, on or off: the limiter brings it to -1 dBFS.
 */
internal class SoundShaper(sampleRate: Int, private val channels: Int, private val mix: Downmix? = null) {
    private val boost = DialogueBoost(sampleRate, channels)
    private val compressor = NightCompressor(sampleRate)
    private val limiter = LookAheadLimiter(framesIn(LOOKAHEAD_S, sampleRate), sampleRate)
    private val night = Ramp(framesIn(RAMP_S, sampleRate))
    private val dialogue = Ramp(framesIn(RAMP_S, sampleRate))

    /** How many channels come out: the mix's when there is one, else as many as go in. */
    val outputChannels: Int = mix?.outputChannels ?: channels

    /** How many frames it holds back to look ahead. */
    val lookahead: Int = limiter.lookahead

    private val delayed = FloatArray(lookahead * outputChannels)
    private var slot = 0

    /** How many frames in the delay line are still to come out: none after a start or a drain, then [lookahead]. */
    private var held = 0
    private val frame = FloatArray(channels)
    private val mixed = FloatArray(outputChannels)

    /** Both are off and nothing is left of them: frames only pass through the delay. Never while mixing. */
    private var resting = mix == null

    /**
     * Shapes the first [frames] frames of [input] as [nightMode] and [dialogueBoost] say now, writes what comes out to
     * [output] (room for as many frames of [outputChannels]) and says how many frames that is: as many as went in, less
     * any the look-ahead still has to fill (up to [lookahead] after a start or a drain).
     */
    fun process(input: FloatArray, frames: Int, output: FloatArray, nightMode: Boolean, dialogueBoost: Boolean): Int {
        val wanted = nightMode || dialogueBoost
        var written = 0
        for (index in 0 until frames) {
            val at = index * channels
            val leaves =
                if (resting && !wanted && peakOf(input, at, channels) <= 1f) {
                    passThrough(input, at, output, written * outputChannels)
                } else {
                    shape(input, at, output, written * outputChannels, nightMode, dialogueBoost)
                }
            if (leaves) written++
        }
        return written
    }

    /**
     * Writes the frames it holds back to [output] (room for [lookahead] frames of [outputChannels]) and says how many:
     * the end of the sound. It looks ahead again from the next frame that comes in, as after a start.
     */
    fun drain(output: FloatArray): Int {
        val count = held
        // The limiter gives a frame's gain as many frames after it came in as it looks ahead, so it is stepped past
        // the frames that come after the end, which need nothing: those it holds then leave exactly as it promised
        // them. When it holds fewer, what leaves first is what stood in front of them, which is never let out.
        if (!resting) repeat(lookahead - held) { limiter.next(1f) }
        for (index in 0 until count) {
            val oldest = (slot + lookahead - held) % lookahead
            val gain = if (resting) 1f else limiter.next(1f)
            emit(oldest * outputChannels, gain, output, index * outputChannels)
            held--
        }
        return count
    }

    // The frame at [at] into the delay as it is; the frame leaving, if any, to [output] at [to].
    private fun passThrough(input: FloatArray, at: Int, output: FloatArray, to: Int): Boolean {
        val base = slot * outputChannels
        val leaves = held == lookahead
        for (c in 0 until channels) {
            if (leaves) output[to + c] = delayed[base + c]
            delayed[base + c] = input[at + c]
        }
        advance()
        return leaves
    }

    private fun shape(
        input: FloatArray,
        at: Int,
        output: FloatArray,
        to: Int,
        nightMode: Boolean,
        dialogueBoost: Boolean,
    ): Boolean {
        night.step(nightMode)
        dialogue.step(dialogueBoost)
        for (c in 0 until channels) frame[c] = input[at + c]
        boost.apply(frame, dialogue.value)
        val gain = compressor.gain(peakOf(frame, 0, channels), night.value)
        for (c in 0 until channels) frame[c] *= gain
        val out =
            mix?.let {
                it.mix(frame, mixed)
                mixed
            } ?: frame
        val leaves = limit(out, output, to)
        resting = mix == null && night.value == 0f && dialogue.value == 0f && limiter.isIdle
        if (resting) {
            boost.reset()
            compressor.reset()
        }
        return leaves
    }

    // Holds [out] back by the look-ahead and writes the frame leaving, if any, to [output] at [to], limited to the
    // ceiling.
    private fun limit(out: FloatArray, output: FloatArray, to: Int): Boolean {
        val limit = limiter.next(requiredGain(peakOf(out, 0, outputChannels)))
        val base = slot * outputChannels
        val leaves = held == lookahead
        if (leaves) emit(base, limit, output, to)
        for (c in 0 until outputChannels) delayed[base + c] = out[c]
        advance()
        return leaves
    }

    private fun emit(from: Int, gain: Float, output: FloatArray, to: Int) {
        for (c in 0 until outputChannels) {
            // The limiter keeps every sample under the ceiling; the clamp only catches a float's last bit of rounding.
            output[to + c] = (delayed[from + c] * gain).coerceIn(-1f, 1f)
        }
    }

    private fun advance() {
        slot = (slot + 1) % lookahead
        if (held < lookahead) held++
    }

    // What a frame whose loudest sample is [peak] needs: over full scale, -1 dBFS whatever is on; over the ceiling,
    // the ceiling; else nothing.
    private fun requiredGain(peak: Float): Float {
        val ceiling = ceiling()
        return when {
            peak > 1f -> CEILING / peak
            peak > ceiling -> ceiling / peak
            else -> 1f
        }
    }

    // A mix is held at -1 dBFS throughout. Otherwise the ceiling comes down from full scale to -1 dBFS as either comes
    // on, and goes back up as both go off.
    private fun ceiling(): Float = if (mix != null) CEILING else 1f - max(night.value, dialogue.value) * (1f - CEILING)

    private fun peakOf(samples: FloatArray, at: Int, count: Int): Float {
        var peak = 0f
        for (c in at until at + count) peak = max(peak, abs(samples[c]))
        return peak
    }

    internal companion object {
        /** How long night mode and dialogue boost take to come in and go out. */
        const val RAMP_S = .05

        /** How far ahead the limiter looks, which is also how many frames the shaper holds back. */
        const val LOOKAHEAD_S = .004

        /** The limiter's ceiling, -1 dBFS. */
        val CEILING = gainOf(-1f)

        fun framesIn(seconds: Double, sampleRate: Int): Int = (seconds * sampleRate).roundToInt().coerceAtLeast(1)
    }
}
