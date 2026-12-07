package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rememberPressed
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.speedLabel
import java.util.Locale
import kotlin.math.min

// `.opts`: a capsule of frost 48 tall, padding 4, its buttons 2 apart; each 40 tall, 12 in and 15 after its words.
private val BarHeight = 48.dp
private val BarInset = 4.dp
private val ButtonGap = 2.dp
private val ButtonHeight = 40.dp

// A button answers the bar's whole 48 dp height (the 4 dp inset above and below it is its own), and the glyph-only
// "More", 44 wide, the 4 dp of the bar's end inset: where it stands and what it draws are as they were.
private val ButtonBleed = (BarHeight - ButtonHeight) / 2
private val MoreBleed = 4.dp
private val ButtonStart = 12.dp
private val ButtonEnd = 15.dp
private val ContentGap = 7.dp
private val Glyph = 20.dp

/** `.opts button.on`: the chrome's ink at 12 % behind the button whose sheet is up. */
private val Lit = VelvetColors.chrome.copy(alpha = .12f)

/**
 * The options bar (`.opts`): what a viewer changes while watching, each with what it is set to. Episodes and Next only
 * for an episode that has them; the button whose sheet is up is lit, its glyph filled. Where they don't all fit (a
 * larger type) the buttons stand without what each is set to ([OptionsPolicy]), so none of them is lost.
 */
@Composable
internal fun OptionsBar(
    state: PlayerUiState,
    actions: PlayerActions,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val open = remember(actions) { { panel: PlayerPanel -> actions.controls.onOpenPanel(panel) } }
    val buttons = remember(state.panel, open) { PanelButtons(state.panel.option, open) }
    val speed = remember(state.tuning.speed) { speedLabel(state.tuning.speed) }
    OptionsRow(modifier.frostGlass(backdrop).height(BarHeight).padding(start = BarInset).testTag("player:options")) {
        if (state.episode != null) {
            PanelOption(buttons, PlayerPanel.Episodes, VelvetGlyph.Episodes, stringResource(R.string.player_episodes))
        }
        PanelOption(
            buttons,
            PlayerPanel.Subtitles,
            VelvetGlyph.Captions,
            stringResource(R.string.player_subtitles),
            state.subtitleWord,
        )
        PanelOption(
            buttons,
            PlayerPanel.Audio,
            VelvetGlyph.Audio,
            stringResource(R.string.player_audio),
            state.audioWord,
        )
        PanelOption(buttons, PlayerPanel.Speed, VelvetGlyph.Speed, stringResource(R.string.player_speed), speed)
        PanelOption(buttons, PlayerPanel.Sources, VelvetGlyph.Layers, stringResource(UiR.string.sources_title))
        state.nextEpisode?.let { next ->
            Option(
                VelvetGlyph.NextEpisode,
                stringResource(R.string.player_next),
                null,
                lit = false,
                { actions.moments.onPlayEpisode(next) },
                Modifier.testTag("player:next"),
            )
        }
        PanelOption(buttons, PlayerPanel.Menu, VelvetGlyph.More, label = null)
    }
}

/** What the bar's buttons that open a panel share: which one is lit, and how a panel opens. */
private class PanelButtons(val lit: OptionKey?, val open: (PlayerPanel) -> Unit)

/** A button that opens [panel]'s sheet: lit while it is up. */
@Composable
private fun PanelOption(
    buttons: PanelButtons,
    panel: PlayerPanel,
    icon: VelvetGlyph,
    label: String?,
    value: String? = null,
) {
    val key = checkNotNull(panel.option) { "$panel has no button" }
    Option(
        icon,
        label,
        value,
        buttons.lit == key,
        { buttons.open(panel) },
        Modifier.testTag("player:open-${panel.name.lowercase(Locale.ROOT)}"),
    )
}

/**
 * One button of the bar: its [icon] (the line at rest, the fill while [lit] or under the finger), its [label] and what
 * it is set to ([value]). Without a label it is the glyph alone ("More"), as wide as it is tall plus 4.
 */
@Composable
private fun Option(
    icon: VelvetGlyph,
    label: String?,
    value: String?,
    lit: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    val typography = VelvetTheme.typography.player
    val description = label ?: stringResource(R.string.player_more)
    Row(
        modifier
            .pressable(onClick, source = source, contentDescription = description)
            .padding(top = ButtonBleed, bottom = ButtonBleed, end = if (label == null) MoreBleed else 0.dp)
            .height(ButtonHeight)
            .background(if (lit) Lit else Color.Transparent, VelvetShapes.pill)
            .padding(start = ButtonStart, end = if (label == null) ButtonStart else ButtonEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(icon, null, Modifier.size(Glyph), active = lit || pressed.value, tint = VelvetColors.chrome)
        label?.let { BasicText(it, Modifier.padding(start = ContentGap), style = typography.option, maxLines = 1) }
        value?.let {
            Layout({ BasicText(it, style = typography.optionValue, maxLines = 1) }, measurePolicy = ValuePolicy)
        }
    }
}

/** The bar's buttons, side by side. */
@Composable
private fun OptionsRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier, OptionsPolicy)
}

/**
 * The bar's buttons, [ButtonGap] apart, each as wide as it is; when they don't all fit, each as narrow as it can be:
 * without what it is set to ([ValuePolicy]).
 */
private object OptionsPolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gap = ButtonGap.roundToPx()
        val gaps = gap * (measurables.size - 1)
        val whole = measurables.sumOf { it.maxIntrinsicWidth(constraints.maxHeight) } + gaps <= constraints.maxWidth
        var end = 0
        val buttons = measurables.mapIndexed { index, button ->
            val start = if (index == 0) 0 else end + gap
            val room = (constraints.maxWidth - start).coerceAtLeast(0)
            val most = if (whole) room else min(room, button.minIntrinsicWidth(constraints.maxHeight))
            val placed = button.measure(constraints.copy(minWidth = 0, maxWidth = most, minHeight = 0))
            end = start + placed.width
            start to placed
        }
        return layout(min(end, constraints.maxWidth), constraints.maxHeight) {
            buttons.forEach { (start, button) -> button.placeRelative(start, 0) }
        }
    }
}

/** What a button is set to, [ContentGap] after its words: whole, or not there where its button has no room for it. */
private object ValuePolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val value = measurables.single()
        val gap = ContentGap.roundToPx()
        if (value.maxIntrinsicWidth(constraints.maxHeight) + gap > constraints.maxWidth) return layout(0, 0) {}
        val placed = value.measure(Constraints())
        return layout(gap + placed.width, placed.height) { placed.placeRelative(gap, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int = 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        ContentGap.roundToPx() + measurables.single().maxIntrinsicWidth(height)
}
