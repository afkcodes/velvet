package codes.afk.velvet.core.designsystem.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.hanji.Glyph
import codes.afk.velvet.core.designsystem.hanji.GlyphInk
import codes.afk.velvet.core.designsystem.hanji.TvFocusSurface
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// A regular button's measure (`.hj-btn`): 44 tall, 20 dp each side, an 18 dp tick 8 dp before the words.
private val PillHeight = 44.dp
private val PillPadding = 20.dp
private val TickGap = 8.dp
private val Tick = 18.dp

/**
 * A pill on TV that is on or off (a choice the viewer makes once, such as "This is my AIOStreams add-on"): [text] on
 * the ink at 8 % while off; while [on], chosen as Hanji marks what is chosen (`.vv-chosen`): the accent's soft tint,
 * its words and a tick in the accent's `-text` ink. Focus is the one TV focus for a control (ADR 0020, amended
 * 2026-12-07): it grows and fills with the exact accent, its words and tick in the scheme's `onAccentFocus`. OK calls
 * [onToggle]; it says it is a switch, on or off, to a screen reader. Moving focus recomposes nothing.
 */
@Composable
public fun TvChoicePill(text: String, on: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val progress = remember { TvFocusProgress() }
    val look = remember(colors, on) { choiceLook(colors, on) }
    val rest = if (on) colors.accentText else colors.fg
    val words = remember(rest, colors, progress) { progress.ink(rest, colors.onAccentFocus) }
    TvFocusSurface(
        onClick = onToggle,
        look = look,
        progress = progress,
        modifier = modifier.height(PillHeight).semantics { toggleableState = ToggleableState(on) },
    ) {
        Row(
            Modifier.fillMaxHeight().padding(horizontal = PillPadding),
            horizontalArrangement = Arrangement.spacedBy(TickGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (on)
                Glyph(VelvetGlyph.Check, Tick, GlyphInk(rest, colors.onAccentFocus) { progress.value }, active = true)
            BasicText(text, style = VelvetTheme.type.button, color = words, maxLines = 1)
        }
    }
}

private fun choiceLook(colors: VelvetColorScheme, on: Boolean): FocusLook =
    FocusLook(
        rest = if (on) colors.accentSoft else colors.secondary,
        restLine = Color.Transparent,
        focused = colors.accent,
        tint = null,
    )
