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

/** The scale of a phone control while it is pressed: it sinks to 97% and springs back. */
@Composable
internal fun rememberPressScale(interactions: MutableInteractionSource): State<Float> {
    val pressed = interactions.collectIsPressedAsState().value
    return animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else 1f,
        animationSpec = tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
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
