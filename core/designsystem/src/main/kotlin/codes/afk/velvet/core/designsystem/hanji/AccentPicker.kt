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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.Accent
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
            AccentOption(accent, label(accent), accent == chosen, PhonePadding)
        }
    }
}

/**
 * The same on TV: a D-pad grid (the arrows move between the swatches, OK chooses). Settings has no picture to take a
 * colour from, so focus is the ring on a lighter surface: the option grows a little and takes the accent's ring.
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
        TvFocusSurface(
            onClick = { onChoose(accent) },
            look = plainLook(colors, Color.Transparent, VelvetRadius.sm),
            progress = progress,
            modifier = Modifier.semantics { selected = accent == chosen }.testTag("accent:${accent.name}"),
        ) {
            AccentOption(accent, label(accent), accent == chosen, TvPadding)
        }
    }
}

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
private fun AccentOption(accent: Accent, label: String, chosen: Boolean, padding: PaddingValues) {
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
            color = { if (chosen) colors.fg else colors.fgDim },
            maxLines = 1,
        )
    }
}

/** An accent's swatch: its stop on a dark or the light paper. */
private fun Accent.swatch(dark: Boolean): Color = Color(stop(dark)).copy(alpha = 1f)
