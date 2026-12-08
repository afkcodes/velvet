package codes.afk.velvet.feature.settings.subtitles.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.GroupPlace
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.ui.ink
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleActions
import codes.afk.velvet.feature.settings.subtitles.label
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Text: how big the words are, and their colour (a picker sheet). */
@Composable
internal fun TextGroup(style: SubtitleStyle, actions: SubtitleStyleActions, modifier: Modifier = Modifier) {
    val showColors = rememberShowColors(style.color, actions)
    val texts = rememberSettingsTexts()
    Group(stringResource(R.string.subtitle_style_group_text), modifier) {
        ChoiceRow(
            stringResource(R.string.subtitle_style_size),
            remember(texts) { labelsOf(SubtitleSize.entries, texts) { it.label } },
            chosen = style.size.ordinal,
            onChoose = { actions.onSize(SubtitleSize.entries[it]) },
            tag = "size",
        )
        GroupRow(
            stringResource(R.string.subtitle_style_color),
            GroupPlace.Last,
            Modifier.testTag("subtitle-style:color"),
            onClick = showColors,
        ) {
            GroupValue(stringResource(style.color.label), swatch = style.color.ink, chevron = showColors != null)
        }
    }
}

/** Readable on any picture: the edge, and how dark the box is (for Box). */
@Composable
internal fun ReadableGroup(style: SubtitleStyle, actions: SubtitleStyleActions, modifier: Modifier = Modifier) {
    val showDarkness = rememberShowBoxDarkness(style.boxDarkness, actions)
    val texts = rememberSettingsTexts()
    Group(stringResource(R.string.subtitle_style_group_readable), modifier) {
        ChoiceRow(
            stringResource(R.string.subtitle_style_edge),
            remember(texts) { labelsOf(SubtitleEdge.entries, texts) { it.label } },
            chosen = style.edge.ordinal,
            onChoose = { actions.onEdge(SubtitleEdge.entries[it]) },
            tag = "edge",
        )
        GroupRow(
            stringResource(R.string.subtitle_style_box_darkness),
            GroupPlace.Last,
            Modifier.testTag("subtitle-style:box-darkness"),
            detail = stringResource(R.string.subtitle_style_box_darkness_detail),
            onClick = showDarkness,
        ) {
            GroupValue(
                stringResource(R.string.subtitle_style_percent, style.boxDarkness.percent),
                chevron = showDarkness != null,
            )
        }
    }
}

/** Position: the height the words rest at, and whether they lift above the player's controls. */
@Composable
internal fun PositionGroup(style: SubtitleStyle, actions: SubtitleStyleActions, modifier: Modifier = Modifier) {
    val texts = rememberSettingsTexts()
    Group(stringResource(R.string.subtitle_style_group_position), modifier) {
        ChoiceRow(
            stringResource(R.string.subtitle_style_height),
            remember(texts) { labelsOf(SubtitleHeight.entries, texts) { it.label } },
            chosen = style.height.ordinal,
            onChoose = { actions.onHeight(SubtitleHeight.entries[it]) },
            tag = "height",
        )
        // The switch's knob stretches while its row is pressed, as Hanji's does under the finger.
        val press = remember { PressSource() }
        GroupRow(
            stringResource(R.string.subtitle_style_keep_clear),
            GroupPlace.Last,
            Modifier.testTag("subtitle-style:keep-clear"),
            detail = stringResource(R.string.subtitle_style_keep_clear_detail),
            onClick = { actions.onKeepClear(!style.keepClearOfControls) },
            press = press,
        ) {
            GroupSwitch(style.keepClearOfControls, press = press)
        }
    }
}

/** Every choice back as it was: one row of its own. */
@Composable
internal fun ResetGroup(actions: SubtitleStyleActions, modifier: Modifier = Modifier) {
    Group(null, modifier) {
        GroupRow(
            stringResource(R.string.subtitle_style_reset),
            GroupPlace.Alone,
            Modifier.testTag("subtitle-style:reset"),
            onClick = actions::onReset,
        )
    }
}

/**
 * A row whose choice is a few segments under its label: Hanji's segmented choice, the chosen one accent-soft. It is the
 * first row of its group's card.
 */
@Composable
private fun ChoiceRow(
    label: String,
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    tag: String,
) {
    GroupRow(
        label,
        GroupPlace.First,
        Modifier.testTag("subtitle-style:$tag"),
        below = { SegmentedChoice(options, chosen, onChoose) },
    )
}

/** Each of [choices]'s words, in their order. */
private fun <T : Enum<T>> labelsOf(
    choices: List<T>,
    texts: SettingsTexts,
    label: (T) -> Int,
): ImmutableList<String> = choices.map { texts.string(label(it)) }.toImmutableList()

/** A group of the page: its label ([title], as the resources have it) over its card of rows, a gutter in. */
@Composable
private fun Group(title: String?, modifier: Modifier = Modifier, rows: @Composable () -> Unit) {
    val label = remember(title) { title?.uppercase() }
    Column(modifier.padding(horizontal = VelvetSpacing.gutter)) {
        GroupHead(label)
        rows()
    }
}
