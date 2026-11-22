package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.focus.tvFocusLift

/**
 * Anything on TV that takes focus and is not a button, pill or list row: a poster in a grid, a key of the on-screen
 * keyboard, a category. It carries no fill of its own ([content] draws it); focus is Marquee's lift (1.07 and a soft
 * shadow), plus a white 10 % fill when [rowFill] is set. Click and long-press come from tv-material's `Surface`.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
public fun TvLiftSurface(
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    rowFill: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.tvFocusLift(interactions, shape, rowFill),
        shape = ClickableSurfaceDefaults.shape(shape),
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
