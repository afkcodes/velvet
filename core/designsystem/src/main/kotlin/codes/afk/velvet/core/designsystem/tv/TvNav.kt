package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.Glyph
import codes.afk.velvet.core.designsystem.hanji.GlyphInk
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val NavHeight = 34.dp
private val NavPadding = 14.dp
private val NavIconPadding = 7.dp
private val NavIconSize = 20.dp

/**
 * A page of the TV's top bar: a text tab. The [current] page is white, the others secondary text. Focus is the one TV
 * focus for a control (ADR 0020, amended 2026-12-07): the tab grows to 1.06 and fills with the exact accent, its words
 * in the scheme's `onAccentFocus`, with no ring. Focus, click and the rest of the D-pad behaviour come from
 * tv-material's `Surface`; moving focus recomposes nothing.
 */
@Composable
public fun TvNavLabel(text: String, current: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val words = remember(current, colors, progress) { progress.ink(navColor(current), colors.onAccentFocus) }
    NavSurface(onClick, current, progress, colors, modifier.height(NavHeight)) {
        BasicText(
            text,
            modifier = Modifier.padding(horizontal = NavPadding),
            style = VelvetTheme.typography.navLabel,
            color = words,
        )
    }
}

/**
 * An icon-only page of the TV's top bar (Search and Settings). [contentDescription] names it for screen readers. The
 * icon is the active glyph (the solid) while the page is current, the outline otherwise; focused, it is a circle of the
 * exact accent with the glyph in the scheme's `onAccentFocus`.
 */
@Composable
public fun TvNavIcon(
    icon: VelvetGlyph,
    contentDescription: String,
    current: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    NavSurface(onClick, current, progress, colors, modifier.height(NavHeight), contentDescription) {
        Box(Modifier.padding(horizontal = NavIconPadding)) {
            Glyph(
                icon,
                NavIconSize,
                GlyphInk(navColor(current), colors.onAccentFocus) { progress.value },
                active = current,
            )
        }
    }
}

private fun navColor(current: Boolean): Color = if (current) VelvetColors.fg else VelvetColors.fg2

@Composable
private fun NavSurface(
    onClick: () -> Unit,
    current: Boolean,
    progress: TvFocusProgress,
    colors: VelvetColorScheme,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    content: @Composable () -> Unit,
) {
    val look = remember(colors) { navLook(colors) }
    TvFocusSurface(
        onClick = onClick,
        look = look,
        progress = progress,
        modifier = modifier.semantics { selected = current },
        contentDescription = contentDescription,
    ) {
        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) { content() }
    }
}

/** A tab or a circle of the top bar: nothing at rest, the exact accent in focus. */
private fun navLook(colors: VelvetColorScheme): FocusLook =
    FocusLook(rest = Color.Transparent, restLine = Color.Transparent, focused = colors.accent, tint = null)
