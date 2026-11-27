package codes.afk.velvet.core.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// The stages of Velvet's own sound shaping (see SoundShaper): pure Kotlin over float samples, so each is tested on the
// JVM with made-up signals.

/** A one-pole smoother's coefficient for a time constant of [seconds] at [sampleRate]. */
internal fun smoothing(seconds: Double, sampleRate: Int): Float = exp(-1.0 / (seconds * sampleRate)).toFloat()

/** [db] decibels as a gain. */
internal fun gainOf(db: Float): Float = 10f.pow(db / DB_PER_DECADE)

/** [gain] in decibels; silence is very quiet rather than minus infinity. */
internal fun decibelsOf(gain: Float): Float = DB_PER_DECADE * log10(gain.coerceAtLeast(SILENCE))

private const val DB_PER_DECADE = 20f
private const val SILENCE = 1e-6f

/** Moves from 0 to 1 and back in a straight line over [frames], so a change is never a click. */
internal class Ramp(frames: Int) {
    private val step = 1f / frames.coerceAtLeast(1)

    /** Where it is: 0 off, 1 on. */
    var value: Float = 0f
        private set

    /** One frame nearer to on or off. */
    fun step(on: Boolean) {
        value = if (on) (value + step).coerceAtMost(1f) else (value - step).coerceAtLeast(0f)
    }
}

/**
 * A second-order filter (RBJ's cookbook, transposed direct form II, in double so a low corner keeps its precision at 48
 * kHz). [highPass] or low-pass at [corner] Hz, Butterworth's Q.
 */
internal class Biquad(sampleRate: Int, corner: Double, highPass: Boolean) {
    private val b0: Double
    private val b1: Double
    private val b2: Double
    private val a1: Double
    private val a2: Double
    private var z1 = 0.0
    private var z2 = 0.0

    init {
        // A corner at or past Nyquist (a low sample rate) is held under it, where the filter is still stable.
        val w0 = 2 * PI * corner.coerceAtMost(sampleRate * MAX_CORNER) / sampleRate
        val alpha = sin(w0) / (2 * BUTTERWORTH_Q)
        val cosW = cos(w0)
        val a0 = 1 + alpha
        val edge = if (highPass) (1 + cosW) / 2 else (1 - cosW) / 2
        b0 = edge / a0
        b1 = (if (highPass) -(1 + cosW) else 1 - cosW) / a0
        b2 = edge / a0
        a1 = -(2 * cosW) / a0
        a2 = (1 - alpha) / a0
    }

    fun next(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y.toFloat()
    }

    fun reset() {
        z1 = 0.0
        z2 = 0.0
    }

    private companion object {
        val BUTTERWORTH_Q = 1 / sqrt(2.0)
        const val MAX_CORNER = .45
    }
}

/** Where voices are: 300 Hz to 4 kHz, a high-pass and a low-pass of the second order. */
internal class VoiceBand(sampleRate: Int) {
    private val low = Biquad(sampleRate, LOW_HZ, highPass = true)
    private val high = Biquad(sampleRate, HIGH_HZ, highPass = false)

    fun next(x: Float): Float = high.next(low.next(x))

    fun reset() {
        low.reset()
        high.reset()
    }

    private companion object {
        const val LOW_HZ = 300.0
        const val HIGH_HZ = 4_000.0
    }
}

/**
 * Dialogue boost: voices raised over music and effects. Where voices are depends on the layout:
 * - with a centre channel (3, 5, 6, 7, 8 or more channels, the centre third, as Android orders them), the centre is
 *   raised 6 dB against the rest: up 3 dB, the others down 3 dB, so the whole stays about as loud;
 * - in stereo (and quad, by its front pair), the voice band of the middle (what left and right share, where a mix puts
 *   voices) is raised 6 dB against the sides, the same 3 up and 3 down;
 * - in mono, the voice band is raised 3 dB against the rest, gently, as there is nothing to tell voices apart by.
 */
internal class DialogueBoost(sampleRate: Int, private val channels: Int) {
    private val voice = VoiceBand(sampleRate)
    private val layout =
        when {
            channels == 1 -> Layout.Mono
            channels == 2 || channels == QUAD -> Layout.FrontPair
            else -> Layout.Centre
        }

    /** Shapes one [frame] in place, [mix] of the way from untouched (0) to boosted (1). */
    fun apply(frame: FloatArray, mix: Float) {
        if (mix == 0f) {
            // Off, it starts again from silence: a filter's old state is not the music now playing.
            voice.reset()
            return
        }
        when (layout) {
            Layout.Mono -> {
                val boosted = MONO_REST * (frame[0] + MONO_LIFT * voice.next(frame[0]))
                frame[0] += mix * (boosted - frame[0])
            }
            Layout.FrontPair -> {
                val middle = voice.next((frame[0] + frame[1]) / 2)
                for (c in 0 until channels) {
                    val boosted = REST * (if (c < 2) frame[c] + middle else frame[c])
                    frame[c] += mix * (boosted - frame[c])
                }
            }
            Layout.Centre -> {
                for (c in 0 until channels) {
                    val boosted = frame[c] * (if (c == CENTRE) VOICE else REST)
                    frame[c] += mix * (boosted - frame[c])
                }
            }
        }
    }

    fun reset() = voice.reset()

    private enum class Layout {
        Mono,
        FrontPair,
        Centre,
    }

    internal companion object {
        /** Android's order puts the centre third: front left, front right, centre. */
        const val CENTRE = 2
        const val QUAD = 4

        /** Voices against the rest, in stereo and with a centre channel. */
        const val RELATIVE_DB = 6f

        /** And in mono, where it is gentler. */
        const val MONO_RELATIVE_DB = 3f

        val VOICE = gainOf(RELATIVE_DB / 2)
        val REST = gainOf(-RELATIVE_DB / 2)

        // Stereo: the middle's band is added once more (twice as loud, +6 dB) and everything goes down 3 dB.
        // Mono: the band is added so it is 3 dB up, and everything goes down half of that.
        val MONO_REST = gainOf(-MONO_RELATIVE_DB / 2)
        val MONO_LIFT = gainOf(MONO_RELATIVE_DB) - 1f
    }
}

/**
 * Night mode's compressor: feed-forward, one gain for every channel (from the loudest of them, so the image never
 * shifts), in decibels over a soft knee. Above [THRESHOLD_DB] the level grows a quarter as fast ([RATIO]); the gain
 * falls in [ATTACK_S] and recovers over [RELEASE_S]; then [MAKEUP_DB] lifts everything, so a quiet line of dialogue
 * comes out louder than it went in and an explosion much quieter.
 */
internal class NightCompressor(sampleRate: Int) {
    private val attack = smoothing(ATTACK_S, sampleRate)
    private val release = smoothing(RELEASE_S, sampleRate)

    /** The gain change now, in decibels (zero or less), before the makeup. */
    private var reductionDb = 0f

    /**
     * The gain for a frame whose loudest sample is [peak], [mix] of the way from 1 (off) to the compressor's. The
     * detector runs whatever [mix] is, so it is ready when night mode comes on.
     */
    fun gain(peak: Float, mix: Float): Float {
        val target = reductionFor(decibelsOf(peak))
        val coefficient = if (target < reductionDb) attack else release
        reductionDb = coefficient * reductionDb + (1 - coefficient) * target
        if (mix == 0f) return 1f
        return 1f + mix * (gainOf(reductionDb + MAKEUP_DB) - 1f)
    }

    fun reset() {
        reductionDb = 0f
    }

    internal companion object {
        const val THRESHOLD_DB = -24f
        const val RATIO = 4f
        const val KNEE_DB = 6f
        const val ATTACK_S = .005
        const val RELEASE_S = .25
        const val MAKEUP_DB = 6f

        /** The static curve: how many decibels a level of [levelDb] comes down by. */
        fun reductionFor(levelDb: Float): Float {
            val over = levelDb - THRESHOLD_DB
            val slope = 1f / RATIO - 1f
            return when {
                2 * over <= -KNEE_DB -> 0f
                2 * over < KNEE_DB -> slope * (over + KNEE_DB / 2).let { it * it } / (2 * KNEE_DB)
                else -> slope * over
            }
        }
    }
}
