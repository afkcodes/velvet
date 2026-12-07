package codes.afk.velvet.feature.settings.subtitles.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.GroupCard
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.theme.mockHeight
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

/** `.group`: 22 dp above each group, 16 dp in. */
private val GroupTop = 22.dp

/**
 * `.srow.col`: 13 above, the label's 20, 10, the segments' 36 and 13 below. Each part rounds to a pixel on its own,
 * which would add one to every such row, so the row is the mock's height, rounded once ([mockHeight]).
 */
private val ChoiceRowHeight = 92.dp

/** Text: how big the words are, and their colour (a picker sheet). */
@Composable
internal fun TextGroup(style: SubtitleStyle, actions: SubtitleStyleActions, modifier: Modifier = Modifier) {
    val showColors = rememberShowColors(style.color, actions)
    val texts = rememberSettingsTexts()
    Group(stringResource(R.string.subtitle_style_group_text).uppercase(), modifier) {
        ChoiceRow(
            stringResource(R.string.subtitle_style_size),
            VelvetGlyph.Captions,
            remember(texts) { segmentsOf(SubtitleSize.entries, texts) { it.label } },
            selected = style.size.name,
            onSelect = { key -> actions.onSize(SubtitleSize.valueOf(key)) },
            tag = "size",
        )
        GroupRow(
            stringResource(R.string.subtitle_style_color),
            Modifier.testTag("subtitle-style:color"),
            icon = VelvetGlyph.Palette,
            ruled = true,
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
    Group(stringResource(R.string.subtitle_style_group_readable).uppercase(), modifier) {
        ChoiceRow(
            stringResource(R.string.subtitle_style_edge),
            VelvetGlyph.Brightness,
            remember(texts) { segmentsOf(SubtitleEdge.entries, texts) { it.label } },
            selected = style.edge.name,
            onSelect = { key -> actions.onEdge(SubtitleEdge.valueOf(key)) },
            tag = "edge",
        )
        GroupRow(
            stringResource(R.string.subtitle_style_box_darkness),
            Modifier.testTag("subtitle-style:box-darkness"),
            icon = VelvetGlyph.Stats,
            detail = stringResource(R.string.subtitle_style_box_darkness_detail),
            ruled = true,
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
    Group(stringResource(R.string.subtitle_style_group_position).uppercase(), modifier) {
        ChoiceRow(
            stringResource(R.string.subtitle_style_height),
            VelvetGlyph.PictureFit,
            remember(texts) { segmentsOf(SubtitleHeight.entries, texts) { it.label } },
            selected = style.height.name,
            onSelect = { key -> actions.onHeight(SubtitleHeight.valueOf(key)) },
            tag = "height",
        )
        // The switch's thumb widens while its row is pressed, as Uta's does.
        val press = remember { PressSource() }
        GroupRow(
            stringResource(R.string.subtitle_style_keep_clear),
            Modifier.testTag("subtitle-style:keep-clear"),
            icon = VelvetGlyph.Clock,
            detail = stringResource(R.string.subtitle_style_keep_clear_detail),
            ruled = true,
            onClick = { actions.onKeepClear(!style.keepClearOfControls) },
            press = press,
        ) {
            GroupSwitch(style.keepClearOfControls, press = press)
        }
    }
}

/** Every choice back as it was: one row on its own card. */
@Composable
internal fun ResetGroup(actions: SubtitleStyleActions, modifier: Modifier = Modifier) {
    Group(null, modifier) {
        GroupRow(
            stringResource(R.string.subtitle_style_reset),
            Modifier.testTag("subtitle-style:reset"),
            icon = VelvetGlyph.Refresh,
            onClick = actions::onReset,
        )
    }
}

/** A row whose choice is a few segments under its label (`.srow.col`), on the card's glass. */
@Composable
private fun ChoiceRow(
    label: String,
    icon: VelvetGlyph,
    segments: ImmutableList<Segment>,
    selected: String,
    onSelect: (String) -> Unit,
    tag: String,
) {
    GroupRow(
        label,
        Modifier.testTag("subtitle-style:$tag").mockHeight(ChoiceRowHeight),
        icon = icon,
        below = { GlassSegments(segments, selected, onSelect, SegmentsSurface.OnGlass, title = label) },
    )
}

/** One segment for each of [choices], keyed by its name, in its words. */
private fun <T : Enum<T>> segmentsOf(
    choices: List<T>,
    texts: SettingsTexts,
    label: (T) -> Int,
): ImmutableList<Segment> = choices.map { Segment(it.name, texts.string(label(it))) }.toImmutableList()

@Composable
private fun Group(title: String?, modifier: Modifier = Modifier, rows: @Composable () -> Unit) {
    Column(modifier.padding(start = Gutter, end = Gutter)) {
        GroupHead(title, GroupTop)
        GroupCard { rows() }
    }
}
