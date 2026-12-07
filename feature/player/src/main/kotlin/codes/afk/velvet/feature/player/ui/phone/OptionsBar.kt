package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rememberPressed
import codes.afk.velvet.core.designsystem.phone.touchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.speedLabel
import java.util.Locale
import kotlin.math.min

// `.pp-row`: the pills 10 apart, each 44 tall (laid out 48), 16 in at each end, glyph 20, its parts 7 apart; "⋯" a 44
// circle (glyph 22).
private val PillGap = 10.dp
private val PillHeight = 44.dp
private val PillSide = 16.dp
private val ContentGap = 7.dp
private val Glyph = 20.dp
private val MoreGlyph = 22.dp

// `.pu-opts`: as many columns as there are controls, 4 apart, each 60 tall; glyph 24, its parts 6 apart, the value
// 3 nearer its label than that.
private val ColumnGap = 4.dp
private val ColumnHeight = 60.dp
private val ColumnGlyph = 24.dp
private val PartGap = 6.dp
private val ValueLift = 3.dp
private const val VALUE_ALPHA = .7f

/**
 * One of the options: its glyph, name and what it is set to, what it does and the test's tag. A [round] one (Episodes,
 * Next) is its glyph alone in a circle in the sideways row, as "⋯" is: there the row holds the film's own four.
 */
@Immutable
private class OptionUi(
    val icon: VelvetGlyph,
    val label: String,
    val value: String?,
    val lit: Boolean,
    val onClick: () -> Unit,
    val tag: String,
    val round: Boolean = false,
)

/** The options' names, in the viewer's language. */
@Immutable
private class OptionNames(
    val episodes: String,
    val subtitles: String,
    val audio: String,
    val speed: String,
    val sources: String,
    val next: String,
    val more: String,
)

@Composable
private fun optionNames(): OptionNames =
    OptionNames(
        episodes = stringResource(R.string.player_episodes),
        subtitles = stringResource(R.string.player_subtitles),
        audio = stringResource(R.string.player_audio),
        speed = stringResource(R.string.player_speed),
        sources = stringResource(UiR.string.sources_title),
        next = stringResource(R.string.player_next),
        more = stringResource(R.string.player_more),
    )

/**
 * What a viewer changes while watching, each with what it is set to: Episodes first and Next last, only for an episode
 * that has them, and between them Subtitles, Audio, Speed and Sources. The one whose sheet is up is lit (its glyph
 * solid).
 */
private fun optionsOf(state: PlayerUiState, actions: PlayerActions, names: OptionNames): List<OptionUi> {
    val lit = state.panel.option
    val open = { panel: PlayerPanel -> { actions.controls.onOpenPanel(panel) } }
    fun of(panel: PlayerPanel, icon: VelvetGlyph, label: String, value: String? = null, round: Boolean = false) =
        OptionUi(
            icon,
            label,
            value,
            panel.option == lit,
            open(panel),
            "player:open-${panel.name.lowercase(Locale.ROOT)}",
            round,
        )
    return listOfNotNull(
        state.episode?.let { of(PlayerPanel.Episodes, VelvetGlyph.Episodes, names.episodes, round = true) },
        of(PlayerPanel.Subtitles, VelvetGlyph.Captions, names.subtitles, state.subtitleWord),
        of(PlayerPanel.Audio, VelvetGlyph.Audio, names.audio, state.audioWord),
        of(PlayerPanel.Speed, VelvetGlyph.Speed, names.speed, speedLabel(state.tuning.speed)),
        of(PlayerPanel.Sources, VelvetGlyph.Layers, names.sources),
        state.nextEpisode?.let { next ->
            OptionUi(
                VelvetGlyph.NextEpisode,
                names.next,
                null,
                lit = false,
                { actions.moments.onPlayEpisode(next) },
                "player:next",
                round = true,
            )
        },
    )
}

/**
 * The options held sideways (`.pp-row`): a row of pills over the film, each carrying its own dark, then "⋯" for More;
 * an episode's Episodes and Next are circles at the row's ends. Where they don't all fit (a larger type) the pills
 * stand without what each is set to ([OptionsPolicy]), so none of them is lost.
 */
@Composable
internal fun OptionsBar(state: PlayerUiState, actions: PlayerActions, modifier: Modifier = Modifier) {
    val names = optionNames()
    val options = optionsOf(state, actions, names)
    Layout(
        {
            options.forEach { if (it.round) OptionCircle(it) else OptionPill(it) }
            CircleButton(
                VelvetGlyph.More,
                names.more,
                { actions.controls.onOpenPanel(PlayerPanel.Menu) },
                Modifier.testTag("player:open-menu"),
                kind = ButtonKind.Over,
                diameter = PillHeight,
                glyph = MoreGlyph,
                active = state.panel.option == OptionKey.More,
            )
        },
        modifier.testTag("player:options"),
        OptionsPolicy,
    )
}

/** An option of the row as its glyph alone in a circle ([OptionUi.round]); its name is what it says. */
@Composable
private fun OptionCircle(option: OptionUi) {
    CircleButton(
        option.icon,
        option.label,
        option.onClick,
        Modifier.testTag(option.tag),
        kind = ButtonKind.Over,
        diameter = PillHeight,
        glyph = MoreGlyph,
        active = option.lit,
    )
}

/** A pill of the row: its glyph (solid while [OptionUi.lit] or under the finger), its name, and what it is set to. */
@Composable
private fun OptionPill(option: OptionUi) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    val type = VelvetTheme.type
    val ink = VelvetTheme.colors.onScrim
    Row(
        Modifier.pressable(option.onClick, source = source, contentDescription = option.label)
            .touchTarget()
            .height(PillHeight)
            .overFill(hairline = true)
            .padding(horizontal = PillSide)
            .testTag(option.tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(option.icon, null, Modifier.size(Glyph), active = option.lit || pressed.value, tint = ink)
        BasicText(
            option.label,
            Modifier.padding(start = ContentGap),
            style = type.playerButton,
            color = { ink },
            maxLines = 1,
        )
        option.value?.let {
            Layout(
                { BasicText(it, style = type.playerButtonValue, color = { ink }, maxLines = 1) },
                measurePolicy = ValuePolicy,
            )
        }
    }
}

/**
 * The row's pills, [PillGap] apart, each as wide as it is; when they don't all fit, each as narrow as it can be:
 * without what it is set to ([ValuePolicy]).
 */
private object OptionsPolicy : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gap = PillGap.roundToPx()
        val gaps = gap * (measurables.size - 1)
        val whole = measurables.sumOf { it.maxIntrinsicWidth(constraints.maxHeight) } + gaps <= constraints.maxWidth
        var end = 0
        var tallest = 0
        val pills = measurables.mapIndexed { index, pill ->
            val start = if (index == 0) 0 else end + gap
            val room = (constraints.maxWidth - start).coerceAtLeast(0)
            val most = if (whole) room else min(room, pill.minIntrinsicWidth(constraints.maxHeight))
            val placed = pill.measure(constraints.copy(minWidth = 0, maxWidth = most, minHeight = 0))
            end = start + placed.width
            tallest = maxOf(tallest, placed.height)
            start to placed
        }
        return layout(min(end, constraints.maxWidth), tallest) {
            pills.forEach { (start, pill) -> pill.placeRelative(start, (tallest - pill.height) / 2) }
        }
    }
}

/** What a pill is set to, [ContentGap] after its words: whole, or not there where its pill has no room for it. */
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

/**
 * The options held upright (`.pu-opts`): a labelled control for each in columns of one width, its glyph over its name
 * and what it is set to, More last. They stand on the black under the film.
 */
@Composable
internal fun UprightOptions(state: PlayerUiState, actions: PlayerActions, modifier: Modifier = Modifier) {
    val names = optionNames()
    val more =
        OptionUi(
            VelvetGlyph.More,
            names.more,
            null,
            state.panel.option == OptionKey.More,
            { actions.controls.onOpenPanel(PlayerPanel.Menu) },
            "player:open-menu",
        )
    val options = optionsOf(state, actions, names) + more
    Row(
        modifier.fillMaxWidth().testTag("player:options"),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
    ) {
        options.forEach { UprightOption(it, Modifier.weight(1f)) }
    }
}

@Composable
private fun UprightOption(option: OptionUi, modifier: Modifier = Modifier) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    val type = VelvetTheme.type
    val ink = VelvetTheme.colors.onScrim
    Column(
        modifier
            .pressable(option.onClick, source = source, contentDescription = option.label)
            .height(ColumnHeight)
            .testTag(option.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        VelvetIcon(option.icon, null, Modifier.size(ColumnGlyph), active = option.lit || pressed.value, tint = ink)
        Spacer(Modifier.height(PartGap))
        BasicText(
            option.label,
            style = type.playerOption,
            color = { ink },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // Every control keeps the value's line, so their glyphs and names stand on one line.
        Spacer(Modifier.height(PartGap))
        BasicText(
            option.value ?: " ",
            Modifier.lifted(ValueLift),
            style = type.playerOptionValue,
            color = { ink.copy(alpha = VALUE_ALPHA) },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Drawn [by] higher and laid out [by] shorter, as a negative top margin does (`margin-top: -3px`). */
private fun Modifier.lifted(by: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val lift = by.roundToPx()
    layout(placeable.width, (placeable.height - lift).coerceAtLeast(0)) { placeable.placeRelative(0, -lift) }
}
