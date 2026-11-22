package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import codes.afk.velvet.core.designsystem.focus.tvFocusLift
import codes.afk.velvet.core.designsystem.theme.VelvetShapes

/**
 * A row of a list on TV, such as one release in the stream list. Focus is Marquee's: the row grows to 1.07 with a soft
 * shadow and a white 10 % fill, never a border. Click and long-press come from tv-material's `Surface`.
 */
@Composable
public fun TvListRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.tvFocusLift(interactions, VelvetShapes.group, rowFill = true),
        shape = ClickableSurfaceDefaults.shape(VelvetShapes.group),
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
