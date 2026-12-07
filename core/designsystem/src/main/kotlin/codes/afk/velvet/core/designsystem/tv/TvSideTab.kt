package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.ta-side a`: a pill 40 tall, its words 14 dp in.
private val TabHeight = 40.dp
private val TabPadding = 14.dp

/**
 * One of a page's sections in the list down its side (TV Settings: Add-ons, Playback, Subtitles, Appearance, About;
 * `.ta-side a`): a pill 40 dp tall with its [text]. The [chosen] one is the accent's soft tint with its words in the
 * accent's `-text` ink; the others' words are dim. Focus is the one TV focus for a control (ADR 0020, amended
 * 2026-12-07): it grows and fills with the exact accent, its words in the scheme's `onAccentFocus`; the chosen one
 * keeps its tint while focus is elsewhere. OK calls [onClick]. Moving focus recomposes nothing: the fill and the words'
 * ink are read while drawing.
 */
@Composable
public fun TvSideTab(text: String, chosen: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val look = remember(colors, chosen) { sideTabLook(colors, chosen) }
    val ink =
        remember(colors, chosen, progress) {
            progress.ink(if (chosen) colors.accentText else colors.fgDim, colors.onAccentFocus)
        }
    TvFocusSurface(
        onClick = onClick,
        look = look,
        progress = progress,
        modifier = modifier.height(TabHeight).semantics { selected = chosen },
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = TabPadding), contentAlignment = Alignment.CenterStart) {
            BasicText(text, style = VelvetTheme.type.tab, color = ink, maxLines = 1)
        }
    }
}

private fun sideTabLook(colors: VelvetColorScheme, chosen: Boolean): FocusLook =
    FocusLook(
        rest = if (chosen) colors.accentSoft else Color.Transparent,
        restLine = Color.Transparent,
        focused = colors.accent,
        tint = null,
    )
