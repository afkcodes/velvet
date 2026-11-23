package codes.afk.velvet.core.designsystem.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A spring as Uta's design writes it (ADR 0016): a response in seconds and a damping fraction, the pair iOS uses.
 *
 * Compose runs the same equation the design solves, so nothing is lost converting: stiffness is `(2 pi / response)^2`,
 * the damping ratio is the fraction, the mass is one. `FeelTest` holds a Compose spring to [at] sample by sample.
 */
@Immutable
public data class Feel(val response: Float, val damping: Float) {

    /** The stiffness Compose wants for this response, at a mass of one. */
    public val stiffness: Float
        get() = (TWO_PI / response) * (TWO_PI / response)

    /** The spring, for a value in its own units. */
    public fun <T> spec(visibilityThreshold: T? = null): SpringSpec<T> = spring(damping, stiffness, visibilityThreshold)

    /** The spring, for a 0 to 1 value, with a rest threshold tight enough not to end it visibly early. */
    public fun progress(): SpringSpec<Float> = spec(REST)

    /**
     * Where the spring is at [seconds], from 0 to 1, leaving at [velocity] (fractions of the distance a second): the
     * design's own `x(t)`.
     */
    public fun at(seconds: Float, velocity: Float = 0f): Float {
        val w = TWO_PI / response
        val z = min(damping, 1f)
        val e = exp(-z * w * seconds)
        if (z >= 1f) return 1f - e * (1f + (w - velocity) * seconds)
        val wd = w * sqrt(max(MIN_ROOT, 1f - z * z))
        return 1f - e * (cos(wd * seconds) + ((z * w - velocity) / wd) * sin(wd * seconds))
    }

    /** How fast [at] is moving at [seconds], in fractions of the distance a second. */
    public fun rateAt(seconds: Float, velocity: Float = 0f): Float {
        val w = TWO_PI / response
        val z = min(damping, 1f)
        val e = exp(-z * w * seconds)
        if (z >= 1f) return e * (velocity + w * (w - velocity) * seconds)
        val wd = w * sqrt(max(MIN_ROOT, 1f - z * z))
        val a = (z * w - velocity) / wd
        return e * (velocity * cos(wd * seconds) + (z * w * a + wd) * sin(wd * seconds))
    }

    /** How long until it stays within .12 % of its rest, in seconds, stepped at 120 Hz as the design does. */
    public val settleSeconds: Float by lazy {
        var last = FIRST_SETTLE
        var t = 0f
        while (t < MAX_SETTLE_SECONDS) {
            if (abs(1f - at(t)) > SETTLED) last = t
            t += STEP
        }
        last + FRAME_60
    }

    public companion object {
        private val TWO_PI = (2.0 * PI).toFloat()
        private const val MIN_ROOT = 1e-6f
        private const val MAX_SETTLE_SECONDS = 4f
        private const val SETTLED = 0.0012f
        private const val FIRST_SETTLE = 0.1f
        private const val STEP = 1f / 120f
        private const val FRAME_60 = 1f / 60f

        /** The rest threshold for a 0 to 1 value. */
        public const val REST: Float = 0.001f

        /** The design's cap on a finger's velocity handed to a spring: 14 distances a second. */
        public const val MAX_HANDED_VELOCITY: Float = 14f
    }
}

/**
 * Uta's springs, at Uta's numbers. Only the ones something in Velvet moves on are here; the others (the modal player,
 * the sheet's close and drag) come with the moment that needs them.
 */
public object Feels {
    /** Push and pop: no overshoot. Also where a hero page settles, as Uta's crate settles its sleeves. */
    public val Nav: Feel = Feel(.44f, 1f)

    /** Tab content fading in. */
    public val Fade: Feel = Feel(.3f, 1f)

    /** Small things that move: the tab bar's highlight and labels. */
    public val Snap: Feel = Feel(.36f, .78f)

    /** Switches. */
    public val Bounce: Feel = Feel(.42f, .66f)

    /** The release after a press, and a glyph that pops when it changes. */
    public val Press: Feel = Feel(.32f, .58f)

    /** Content settling: a page's parts entering, the hero's words. */
    public val Soft: Feel = Feel(.62f, 1f)

    /** A page let go past the threshold of an edge swipe. */
    public val BackOut: Feel = Feel(.38f, 1f)

    /** A page let go short of it. */
    public val BackReturn: Feel = Feel(.36f, 1f)

    /** A sheet coming up. */
    public val Sheet: Feel = Feel(.46f, .86f)

    /** A sheet closing. */
    public val SheetClose: Feel = Feel(.4f, 1f)

    /** A sheet dragged down and let go past the threshold. */
    public val DragOut: Feel = Feel(.42f, 1f)

    /** A sheet let go short of it. */
    public val SheetReturn: Feel = Feel(.38f, .84f)

    /** A shared cover in flight, from a card into a title's hero. */
    public val Ghost: Feel = Feel(.5f, .84f)

    /**
     * A finger's speed as the velocity to hand a spring, in the value's own units a second: its speed over what is left
     * to travel, capped as the design does. The 60 dp floor is the design's too.
     *
     * @param speedPerMs the finger, in dp per millisecond.
     * @param left how far the value still has to go, in dp.
     */
    public fun handedVelocity(speedPerMs: Float, left: Float): Float =
        min(abs(speedPerMs) * MS_PER_SECOND / max(FLOOR_DP, left), Feel.MAX_HANDED_VELOCITY)

    private const val FLOOR_DP = 60f
    private const val MS_PER_SECOND = 1000f
}

/**
 * The CSS timing curves the design uses for what is not a spring: an opacity, a colour. Its `transition: opacity .25s
 * ease` is `tween(250, easing = Css.Ease)`.
 */
public object Css {
    public val Ease: Easing = CubicBezierEasing(.25f, .1f, .25f, 1f)
    public val EaseOut: Easing = CubicBezierEasing(0f, 0f, .58f, 1f)

    /** Not the design's: `cubic-bezier(.33, 1, .68, 1)`, Uta's curve for what it has no word for ([Arrives]). */
    public val EaseOutCubic: Easing = CubicBezierEasing(.33f, 1f, .68f, 1f)
}
