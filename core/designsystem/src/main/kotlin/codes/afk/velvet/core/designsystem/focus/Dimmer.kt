package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest

/** CSS `ease`, which the prototype uses for dimming and lighting cards. */
internal val CssEase: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)

private const val DIM_STEPS = 12

/**
 * The colour filters that take a card from lit to dimmed to [brightness] (and [saturation]), in [DIM_STEPS] steps built
 * once so that animating a dim allocates nothing. Step 0 is null: a lit card has no filter at all.
 */
internal class DimLevels(brightness: Float, saturation: Float = 1f) {
    private val filters: Array<ColorFilter?> =
        Array(DIM_STEPS + 1) { step ->
            if (step == 0) return@Array null
            val progress = step.toFloat() / DIM_STEPS
            val scale = 1f - (1f - brightness) * progress
            val matrix = ColorMatrix().apply { setToSaturation(1f - (1f - saturation) * progress) }
            matrix *= ColorMatrix().apply { setToScale(scale, scale, scale, 1f) }
            ColorFilter.colorMatrix(matrix)
        }

    /** The filter for a card that is [level] (0 lit, 1 fully dimmed) of the way to dimmed. */
    fun filter(level: Float): ColorFilter? = filters[(level * DIM_STEPS).roundToInt().coerceIn(0, DIM_STEPS)]
}

/**
 * "House lights down" for one card: a level, 0 lit to 1 dimmed, that follows the screen's [spotlight] and is 0 while
 * the card itself is [focused]. Only draw and graphics-layer lambdas read [level].
 */
@Stable
internal class Dimmer(private val spotlight: Spotlight, private val focused: State<Boolean>) {
    private val animated = Animatable(0f)

    val level: Float
        get() = animated.value

    /** Follows the spotlight until cancelled. */
    suspend fun follow() {
        snapshotFlow { spotlight.isLit && !focused.value }
            .collectLatest { dimmed ->
                animated.animateTo(if (dimmed) 1f else 0f, tween(VelvetMotion.DimMillis, easing = CssEase))
            }
    }
}
