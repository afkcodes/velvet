package codes.afk.velvet.core.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/** Velvet's motion: one standard curve, a few durations, and the spring Projector focus uses. */
public object VelvetMotion {
    /** `cubic-bezier(.2, .7, .2, 1)`: every transition except the focus spring. */
    public val standardEasing: Easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

    /** Press and focus changes of buttons. */
    public const val FastMillis: Int = 200

    /** One row scroll step, and the same for Loupe: a single glide with no overshoot. */
    public const val ScrollMillis: Int = 400

    /** Dimming and lighting of cards when focus moves. */
    public const val DimMillis: Int = 450

    /** Cross-fade of key art when the title it shows changes. */
    public const val ArtMillis: Int = 600

    /**
     * Focus scale of Projector: a slight overshoot (about 3%) that settles in roughly a third of a second. Scrolling
     * never uses it.
     */
    public val focusSpring: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 260f)
}
