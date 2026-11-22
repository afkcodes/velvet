package codes.afk.velvet.core.designsystem.icon

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import codes.afk.velvet.core.designsystem.theme.VelvetColors

/**
 * Draws [icon]: outlined at rest, filled when the element it sits on is focused, selected, current or on ([active]).
 * Transport and status icons ([PhosphorIcon.alwaysFill]) are always filled and ignore [active].
 *
 * An icon is 24 dp unless the caller sizes it with [modifier]. [contentDescription] is null for an icon that only
 * decorates a labelled element, which is most of them.
 */
@Composable
public fun VelvetIcon(
    icon: PhosphorIcon,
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
