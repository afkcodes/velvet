package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The picker is two rows of six (`.acc-set`), in the order [Accent] lists them. */
private const val PER_ROW = 6
private val ColumnGap = 4.dp
private val Swatch = 28.dp
private val SwatchGap = 7.dp
private val ChosenRing = 1.5.dp

/** The chosen swatch's ring stands 4 dp out from it (`inset: -4px`). */
private val ChosenRingOut = 4.dp
private val PhonePadding = PaddingValues(start = 2.dp, end = 2.dp, top = 10.dp, bottom = 9.dp)
private val TvPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 8.dp, bottom = 7.dp)

/**
 * Hanji's accent picker on the phone (`.acc-set`): the twelve accents in two rows of six, each a 28 dp swatch in its
 * stop for the current paper over its name ([label]); the [chosen] one has the ink's ring around it and its name in the
 * ink. A tap chooses ([onChoose]).
 */
@Composable
public fun AccentPicker(
    chosen: Accent,
    onChoose: (Accent) -> Unit,
    label: (Accent) -> String,
    modifier: Modifier = Modifier,
) {
    AccentGrid(modifier) { accent ->
        Box(
            Modifier.pressable(onClick = { onChoose(accent) }, scale = PressScale.TAB, role = Role.RadioButton)
                .semantics { selected = accent == chosen }
                .testTag("accent:${accent.name}"),
            contentAlignment = Alignment.Center,
        ) {
            val colors = VelvetTheme.colors
            val ink = colors.nameInk(accent == chosen)
            AccentOption(accent, label(accent), accent == chosen, PhonePadding, remember(ink) { ColorProducer { ink } })
        }
    }
}

/**
 * The same on TV: a D-pad grid (the arrows move between the swatches, OK chooses). A swatch keeps its own colour in
 * focus (ADR 0020, amended 2026-12-07): the option grows a little, with no fill, ring or shadow, and its name turns the
 * exact accent.
 */
@Composable
public fun TvAccentPicker(
    chosen: Accent,
    onChoose: (Accent) -> Unit,
    label: (Accent) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = VelvetTheme.colors
    AccentGrid(modifier) { accent ->
        val progress = remember { TvFocusProgress() }
        val isChosen = accent == chosen
        val name = remember(colors, isChosen, progress) { progress.ink(colors.nameInk(isChosen), colors.accent) }
        TvFocusSurface(
            onClick = { onChoose(accent) },
            look = SwatchLook,
            progress = progress,
            modifier = Modifier.semantics { selected = isChosen }.testTag("accent:${accent.name}"),
        ) {
            AccentOption(accent, label(accent), isChosen, TvPadding, name)
        }
    }
}

/** A swatch in focus: grown, and nothing drawn behind it. */
private val SwatchLook =
    FocusLook(
        rest = Color.Transparent,
        restLine = Color.Transparent,
        focused = Color.Transparent,
        tint = null,
        corner = VelvetRadius.sm,
        glow = 0f,
    )

/** An accent's name: the chosen one in the ink, the others dim. */
private fun VelvetColorScheme.nameInk(chosen: Boolean): Color = if (chosen) fg else fgDim

@Composable
private fun AccentGrid(modifier: Modifier = Modifier, option: @Composable (Accent) -> Unit) {
    Column(modifier) {
        Accent.entries.chunked(PER_ROW).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
                row.forEach { accent ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { option(accent) }
                }
            }
        }
    }
}

@Composable
private fun AccentOption(accent: Accent, label: String, chosen: Boolean, padding: PaddingValues, name: ColorProducer) {
    val colors = VelvetTheme.colors
    val swatch = remember(accent, colors) { accent.swatch(colors.isDark) }
    Column(
        Modifier.fillMaxWidth().padding(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SwatchGap),
    ) {
        Spacer(
            Modifier.size(Swatch).drawBehind {
                drawCircle(swatch)
                if (chosen) {
                    val ring = ChosenRing.toPx()
                    drawCircle(
                        colors.fg,
                        radius = size.minDimension / 2f + ChosenRingOut.toPx() + ring / 2f,
                        style = Stroke(ring),
                    )
                }
            }
        )
        BasicText(
            label,
            style = VelvetTheme.type.label,
            color = name,
            maxLines = 1,
        )
    }
}

/** An accent's swatch: its stop on a dark or the light paper. */
private fun Accent.swatch(dark: Boolean): Color = Color(stop(dark)).copy(alpha = 1f)
