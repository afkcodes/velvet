package codes.afk.velvet.core.designsystem.icon

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/**
 * Draws [icon], solid (Phosphor Fill), in [tint]. State shows in the colour of the icon and its label, never its
 * weight.
 *
 * An icon is 24 dp unless the caller sizes it with [modifier]. [contentDescription] is null for an icon that only
 * decorates a labelled element, which is most of them.
 */
@Composable
public fun VelvetIcon(
    icon: PhosphorIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = VelvetColors.fg,
) {
    val colorFilter = remember(tint) { ColorFilter.tint(tint) }
    Image(
        imageVector = icon.vector,
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = colorFilter,
    )
}
