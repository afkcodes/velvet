package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * A row of a list on a TV panel (a subtitle track, a chapter, a switch): nothing at rest, and in focus the one TV
 * treatment where there is no picture (ADR 0020): the lighter surface under a 2 dp ring in the accent, Hanji's medium
 * radius. It keeps its size, so a row never covers its neighbours or is cut by its list. Click and [onLongClick] come
 * from tv-material; moving focus recomposes nothing.
 */
@Composable
public fun TvRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val look =
        remember(colors) {
            FocusLook(
                rest = Color.Transparent,
                restLine = Color.Transparent,
                plain = colors.focusSurface,
                ring = colors.accent,
                tint = null,
                corner = VelvetRadius.md,
                scale = 1f,
            )
        }
    TvFocusSurface(
        onClick = onClick,
        look = look,
        progress = progress,
        modifier = modifier,
        onLongClick = onLongClick,
    ) {
        Box(content = content)
    }
}
