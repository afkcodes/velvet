package codes.afk.velvet.core.designsystem.phone

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import codes.afk.velvet.core.designsystem.theme.VelvetMotion

private const val PRESSED_SCALE = 0.97f

/** How far the Home mock's controls sink under the finger (`:active`), and how fast. */
internal object PressScales {
    const val GLASS_CIRCLE = 0.92f
    const val PILL = 0.95f
    const val CARD = 0.965f
    const val MILLIS = 120
}

/** The scale of a phone control while it is pressed: it sinks to [pressedScale] and springs back. */
@Composable
internal fun rememberPressScale(
    interactions: MutableInteractionSource,
    pressedScale: Float = PRESSED_SCALE,
    millis: Int = VelvetMotion.FastMillis,
): State<Float> {
    val pressed = interactions.collectIsPressedAsState().value
    return animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(millis, easing = VelvetMotion.standardEasing),
        label = "pressScale",
    )
}

/** Applies [scale] in the graphics layer, so a press never recomposes the control. */
internal fun Modifier.pressScale(scale: State<Float>): Modifier = graphicsLayer {
    scaleX = scale.value
    scaleY = scale.value
}

/** A tappable control: a button role, with Velvet's own press feedback instead of a ripple. */
internal fun Modifier.tappable(interactions: MutableInteractionSource, onClick: () -> Unit): Modifier =
    clickable(interactionSource = interactions, indication = null, role = Role.Button, onClick = onClick)
