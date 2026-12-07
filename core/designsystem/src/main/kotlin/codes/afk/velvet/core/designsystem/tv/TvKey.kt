package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.Glyph
import codes.afk.velvet.core.designsystem.hanji.GlyphInk
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val KeyGlyph = 18.dp

/**
 * A key of an on-screen keyboard on TV (Search's letters): its [text] in the dim ink on the page at rest. Focus is the
 * one TV focus for a control (ADR 0020, amended 2026-12-07): the key grows and fills with the exact accent, its words
 * in the scheme's `onAccentFocus`. OK calls [onClick]. Size it with [modifier]; moving focus recomposes nothing.
 */
@Composable
public fun TvKey(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val ink = remember(colors, progress) { progress.ink(colors.fgDim, colors.onAccentFocus) }
    TvFocusSurface(
        onClick = onClick,
        look = remember(colors) { keyLook(colors) },
        progress = progress,
        modifier = modifier,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            BasicText(text, style = VelvetTheme.type.button, color = ink, maxLines = 1)
        }
    }
}

/**
 * A key that is a glyph (Delete): [TvKey]'s look, its glyph turning from the dim ink to the scheme's `onAccentFocus` as
 * focus comes.
 */
@Composable
public fun TvGlyphKey(
    icon: VelvetGlyph,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    TvFocusSurface(
        onClick = onClick,
        look = remember(colors) { keyLook(colors) },
        progress = progress,
        modifier = modifier,
        contentDescription = contentDescription,
    ) {
        val ink = remember(colors, progress) { GlyphInk(colors.fgDim, colors.onAccentFocus) { progress.value } }
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Glyph(icon, KeyGlyph, ink) }
    }
}

private fun keyLook(colors: VelvetColorScheme): FocusLook =
    FocusLook(
        rest = Color.Transparent,
        restLine = Color.Transparent,
        focused = colors.accent,
        tint = null,
        corner = VelvetRadius.xs,
    )
