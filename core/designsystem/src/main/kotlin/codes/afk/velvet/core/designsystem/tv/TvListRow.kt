package codes.afk.velvet.core.designsystem.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.focus.LocalSpotlight
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private const val LIGHT_ALPHA = 0.34f
private const val STEPPED_BACK_ALPHA = 0.5f

/**
 * A row of a list on TV, such as one release in the stream list. Focus is light, not a border or a scale: the focused
 * row is lit from the left in the title's tint, and every other row steps back to half brightness while one is lit
 * (Projector's language for lists). Click and long-press come from tv-material's `Surface`; nothing grows, so a row
 * never overlaps its neighbours.
 */
@Composable
public fun TvListRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val focused = interactions.collectIsFocusedAsState().value
    val spotlight = LocalSpotlight.current
    DisposableEffect(focused) {
        if (focused) spotlight.enter()
        onDispose { if (focused) spotlight.leave() }
    }
    val light =
        animateFloatAsState(
            targetValue = if (focused) 1f else 0f,
            animationSpec = tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
            label = "rowLight",
        )
    val tint = VelvetTheme.tint.tint
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier =
            modifier
                .graphicsLayer { alpha = if (spotlight.isLit && !focused) STEPPED_BACK_ALPHA else 1f }
                .drawBehind {
                    val strength = light.value
                    if (strength > 0f) {
                        drawRect(
                            Brush.horizontalGradient(
                                listOf(tint.copy(alpha = LIGHT_ALPHA * strength), Color.Transparent)
                            )
                        )
                    }
                },
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.card),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = Color.Unspecified,
                focusedContainerColor = Color.Transparent,
                focusedContentColor = Color.Unspecified,
                pressedContainerColor = Color.Transparent,
                pressedContentColor = Color.Unspecified,
            ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {
        Box(content = content)
    }
}
