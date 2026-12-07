package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** Hanji's rows never grow: a grown row would clip at its list's or its panel's edge (`tv-sources`). */
private const val ROW_SCALE = 1f

/**
 * A row of a list on TV: a setting, a choice in a dialog, a release. Focus is the one TV treatment where there is no
 * picture to take a colour from (ADR 0020): the row takes the accent's ring on the lighter surface, at Hanji's medium
 * radius, and does not grow. Give the row's words room inside the fill with the [content]'s padding. Click and
 * long-press come from tv-material; moving focus recomposes nothing.
 */
@Composable
public fun TvListRow(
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
                scale = ROW_SCALE,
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
