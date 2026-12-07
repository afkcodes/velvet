package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val KeyGlyph = 18.dp

/**
 * A key of an on-screen keyboard on TV (Search's letters): its [text] in the dim ink on the page at rest. Focus is the
 * one TV focus where there is no picture: the key grows and takes the accent's ring on the lighter surface, its words
 * in the ink. OK calls [onClick]. Size it with [modifier]; moving focus recomposes nothing.
 */
@Composable
public fun TvKey(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val ink = remember(colors, progress) { ColorProducer { lerp(colors.fgDim, colors.fg, progress.shown()) } }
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

/** A key that is a glyph (Delete): [TvKey]'s look, its glyph turning from the dim ink to the ink as focus comes. */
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
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { FadingGlyph(icon, colors, progress) }
    }
}

/**
 * The glyph drawn twice from the painter's own cached picture, in the dim ink and in the ink at alphas that follow
 * focus: a picture drawn at an alpha needs no layer, and nothing is made while focus moves.
 */
@Composable
private fun FadingGlyph(icon: VelvetGlyph, colors: VelvetColorScheme, progress: TvFocusProgress) {
    val painter = rememberVectorPainter(icon.vector(active = false))
    val rest = remember(colors) { ColorFilter.tint(colors.fgDim) }
    val focused = remember(colors) { ColorFilter.tint(colors.fg) }
    Spacer(
        Modifier.size(KeyGlyph).drawBehind {
            val shown = progress.shown()
            with(painter) {
                if (shown < 1f) draw(size, alpha = 1f - shown, colorFilter = rest)
                if (shown > 0f) draw(size, alpha = shown, colorFilter = focused)
            }
        }
    )
}

private fun TvFocusProgress.shown(): Float = value.coerceIn(0f, 1f)

private fun keyLook(colors: VelvetColorScheme): FocusLook =
    FocusLook(
        rest = Color.Transparent,
        restLine = Color.Transparent,
        plain = colors.focusSurface,
        ring = colors.accent,
        tint = null,
        corner = VelvetRadius.xs,
    )
