package codes.afk.velvet.core.designsystem.icon

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/**
 * Draws [icon] in [tint]: Hanji's outline at rest, its solid when the element it sits on is [active] (the current page,
 * an on or selected toggle, a pressed button, a focused TV control). Play, Pause and the marks that state a fact
 * ([VelvetGlyph.solid]) are always the solid.
 *
 * An icon is 24 dp unless the caller sizes it with [modifier]. [contentDescription] is null for an icon that only
 * decorates a labelled element, which is most of them.
 */
@Composable
public fun VelvetIcon(
    icon: VelvetGlyph,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color = VelvetColors.fg,
) {
    val colorFilter = remember(tint) { ColorFilter.tint(tint) }
    Image(
        imageVector = icon.vector(active),
        contentDescription = contentDescription,
        modifier = modifier,
        colorFilter = colorFilter,
    )
}
