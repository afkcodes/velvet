package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceBorder
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ClickableSurfaceGlow
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/** Velvet has no focus borders: every tv-material surface gets this instead of the library's default ring. */
@Composable
internal fun noBorder(): ClickableSurfaceBorder =
    ClickableSurfaceDefaults.border(
        border = Border.None,
        focusedBorder = Border.None,
        pressedBorder = Border.None,
        disabledBorder = Border.None,
        focusedDisabledBorder = Border.None,
    )

/** And no tv-material glow: light comes from the focus style, or from the primary button's own tint. */
internal fun noGlow(): ClickableSurfaceGlow = ClickableSurfaceDefaults.glow()

/**
 * An invisible tv-material `Surface` laid over a card: it brings D-pad focus, click and long-press, and shows nothing,
 * so the card's look is entirely the focus style's. Focus changes are reported through [interactions].
 */
@Composable
internal fun TvFocusTarget(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    interactions: MutableInteractionSource,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        onLongClick = onLongClick,
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.card),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = Color.Transparent,
                focusedContainerColor = Color.Transparent,
                focusedContentColor = Color.Transparent,
                pressedContainerColor = Color.Transparent,
                pressedContentColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                disabledContentColor = Color.Transparent,
            ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
        border = noBorder(),
        glow = noGlow(),
        interactionSource = interactions,
    ) {}
}
