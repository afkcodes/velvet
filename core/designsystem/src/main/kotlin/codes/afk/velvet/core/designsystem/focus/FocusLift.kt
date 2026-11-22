package codes.afk.velvet.core.designsystem.focus

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion

/** Marquee's TV focus: a focused button, pill or row grows to this, and casts a soft shadow. Never a border. */
public const val FOCUS_LIFT_SCALE: Float = 1.07f

/** A focused list row also gets this fill, white at 10 %. */
private val RowFill = Color.White.copy(alpha = 0.10f)

/** `0 14 34 black 55 %` of the mockups, as the nearest elevation shadow. */
private val LiftElevation = 18.dp

/**
 * The TV focus of buttons, pills and rows (design/DESIGN.md, "TV focus"): scale 1.07 and a soft shadow, plus a white 10
 * % fill when [rowFill] is set (list rows). [interactions] is the source the focusable (a tv-material `Surface`)
 * reports focus through. The animated value is read in the graphics layer and draw lambdas only, so a focus move
 * recomposes nothing but this call's own caller.
 */
@Composable
public fun Modifier.tvFocusLift(
    interactions: MutableInteractionSource,
    shape: Shape,
    rowFill: Boolean = false,
): Modifier {
    val focused = interactions.collectIsFocusedAsState().value
    val progress =
        animateFloatAsState(
            targetValue = if (focused) 1f else 0f,
            animationSpec = tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
            label = "focusLift",
        )
    val outline = shape
    val lifted = graphicsLayer {
        val lift = progress.value
        val scale = 1f + (FOCUS_LIFT_SCALE - 1f) * lift
        scaleX = scale
        scaleY = scale
        shadowElevation = LiftElevation.toPx() * lift
        ambientShadowColor = VelvetColors.shadow
        spotShadowColor = VelvetColors.shadow
        this.shape = outline
        clip = false
    }
    return if (!rowFill) {
        lifted
    } else {
        lifted.drawBehind {
            val lift = progress.value
            if (lift > 0f) {
                drawOutline(outline.createOutline(size, layoutDirection, this), RowFill, alpha = lift)
            }
        }
    }
}
