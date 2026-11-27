package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.EpisodesUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.TrackRowUi
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

// `.ppanel`: the full height at the right edge, padding 22 at the top, 28 at the left and 26 at the right.
private val TracksWidth = 540.dp
private val EpisodesWidth = 470.dp
private val PanelTop = 22.dp
private val PanelStart = 28.dp
private val PanelEnd = 26.dp
private val CloseSize = 36.dp
private val CloseGlyph = 20.dp

// `.cols`: 14 under the heading, two columns 22 apart; each list's label 10 in and 6 above its rows.
private val ColumnsAbove = 14.dp
private val ColumnGap = 22.dp
private val RowInset = 10.dp
private val LabelBelow = 6.dp

// `.opt`: radius 12, 8 between its parts; the tag 17 tall, 5 in, radius 4; the tick 18. The mock has it 40 tall; rows
// with no gap between them have no room for a target past their own edges, so each is 48 tall, its words centred.
private val ChoiceHeight = MinimumTouchTarget
private val ChoiceShape = RoundedCornerShape(12.dp)
private val ChoiceGap = 8.dp
private val TagHeight = 17.dp
private val TagInset = 5.dp
private val TagLine = VelvetColors.fg.copy(alpha = .32f)
private val TickSize = 18.dp

// `.more2`: 10 in, its glyph 15 and 6 before its words. It is 36 tall in the mock, 6 below the list: 48 tall, with no
// gap, puts its words where they were.
private val LinkHeight = MinimumTouchTarget
private val LinkGap = 6.dp
private val LinkGlyph = 15.dp

/** What a side panel shows, kept whole so it slides out as it was. */
@Immutable
internal sealed interface SideContent {
    val width: Dp

    data class Tracks(
        val audio: ImmutableList<TrackRowUi>,
        val subtitles: ImmutableList<TrackRowUi>,
        val sound: SoundUi,
    ) : SideContent {
        override val width: Dp
            get() = TracksWidth
    }

    data class Episodes(val episodes: EpisodesUi) : SideContent {
        override val width: Dp
            get() = EpisodesWidth
    }
}

internal fun sideContentOf(state: PlayerUiState): SideContent? =
    when (state.panel) {
        PlayerPanel.Audio,
        PlayerPanel.Subtitles -> SideContent.Tracks(state.audioTracks, state.subtitleTracks, state.sound)
        PlayerPanel.Episodes -> state.episodes?.let(SideContent::Episodes)
        else -> null
    }

/**
 * The side panels (`.ppanel`): a sheet of the panel's glass that slides in from the right edge on Uta's `Nav`, over the
 * stage dimmed under it, the film going on. A tap beside it closes it. Its glass reads [stage], everything under it.
 */
@Composable
internal fun BoxScope.SidePanels(state: PlayerUiState, actions: PlayerActions, stage: Backdrop?) {
    Appearing(sideContentOf(state), Feels.Nav) { content, shown ->
        Box(
            Modifier.matchParentSize()
                .pointerInput(actions) { detectTapGestures { actions.controls.onClosePanel() } }
                .testTag("player:panel-scrim")
        )
        Column(
            Modifier.align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(content.width)
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, placeable.height) {
                        placeable.place(((1f - shown()) * placeable.width).roundToInt(), 0)
                    }
                }
                .castShadowLeft()
                .frostGlass(stage, radius = 0.dp, tracks = { shown() }, style = GlassStyle.Sheet)
                .litLeftEdge()
                .pointerInput(Unit) { detectTapGestures {} }
                .padding(start = PanelStart, end = PanelEnd, top = PanelTop)
                .testTag("player:panel")
        ) {
            when (content) {
                is SideContent.Tracks -> TracksPanel(content, actions)
                is SideContent.Episodes -> EpisodesPanel(content.episodes, actions)
            }
        }
    }
}

/** A panel's heading and its close button, on one line. */
@Composable
internal fun PanelHeading(title: String, actions: PlayerActions) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BasicText(title, Modifier.weight(1f), style = VelvetTheme.typography.player.panelTitle)
        Box(
            Modifier.pressable(
                    actions.controls::onClosePanel,
                    contentDescription = stringResource(R.string.player_close),
                )
                .size(CloseSize)
                .background(VelvetColors.line, VelvetShapes.circle)
                .testTag("player:close-panel"),
            contentAlignment = Alignment.Center,
        ) {
            VelvetIcon(RemixIcon.Close, null, Modifier.size(CloseGlyph), tint = VelvetColors.chrome)
        }
    }
}

/**
 * Subtitles & Audio (the mock's `player-panel`): the two lists side by side, the choice playing lit and ticked, each
 * track by its name and a tag; under each list, its delay, and under the audio's, night mode and dialogue boost.
 */
@Composable
private fun ColumnScope.TracksPanel(tracks: SideContent.Tracks, actions: PlayerActions) {
    PanelHeading(stringResource(R.string.player_subtitles_and_audio), actions)
    Spacer(Modifier.height(ColumnsAbove))
    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(ColumnGap)) {
        TrackList(
            stringResource(R.string.player_subtitles),
            tracks.subtitles,
            { actions.transport.onSelectSubtitle(it.id) },
            stringResource(R.string.player_subtitle_delay),
            { actions.controls.onOpenPanel(PlayerPanel.SubtitleDelay) },
            Modifier.weight(1f),
        )
        TrackList(
            stringResource(R.string.player_audio),
            tracks.audio,
            { row -> row.id?.let(actions.transport::onSelectAudio) },
            stringResource(R.string.player_audio_delay),
            { actions.controls.onOpenPanel(PlayerPanel.AudioDelay) },
            Modifier.weight(1f),
        ) {
            SoundSwitches(tracks.sound, actions.tuning)
        }
    }
}

@Composable
private fun TrackList(
    label: String,
    rows: ImmutableList<TrackRowUi>,
    onChoose: (TrackRowUi) -> Unit,
    link: String,
    onLink: () -> Unit,
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit = {},
) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        BasicText(
            label.uppercase(Locale.ROOT),
            Modifier.padding(start = RowInset, end = RowInset, bottom = LabelBelow),
            style = VelvetTheme.typography.player.label,
        )
        rows.forEach { row -> TrackChoice(row, { onChoose(row) }) }
        Row(
            Modifier.fillMaxWidth()
                .rowPress(onLink, contentInset = RowInset)
                .height(LinkHeight)
                .padding(horizontal = RowInset),
            horizontalArrangement = Arrangement.spacedBy(LinkGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VelvetIcon(RemixIcon.Clock, null, Modifier.size(LinkGlyph), tint = VelvetColors.fg2)
            BasicText(link, style = VelvetTheme.typography.player.link)
        }
        footer()
        // Scrolled to its end, a list stands clear of the navigation bar whenever one is there (the player hides it).
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
    }
}

/** One track (`.opt`): its name and tag; the one playing lit, its name bolder and Bone, with a tick at its end. */
@Composable
private fun TrackChoice(row: TrackRowUi, onClick: () -> Unit) {
    val typography = VelvetTheme.typography.player
    val key = row.id?.let { "${it.groupIndex}-${it.trackIndex}" } ?: "off"
    Row(
        Modifier.fillMaxWidth()
            .rowPress(onClick, contentDescription = row.label, contentInset = RowInset)
            .height(ChoiceHeight)
            .then(if (row.selected) Modifier.background(VelvetColors.chromeOn, ChoiceShape) else Modifier)
            .padding(horizontal = RowInset)
            .semantics { selected = row.selected }
            .testTag("panel:$key"),
        horizontalArrangement = Arrangement.spacedBy(ChoiceGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(row.name, style = if (row.selected) typography.choiceOn else typography.choice, maxLines = 1)
        row.tag?.let { Tag(it) }
        if (row.selected) {
            Spacer(Modifier.weight(1f))
            VelvetIcon(RemixIcon.Check, null, Modifier.size(TickSize), active = true, tint = VelvetColors.fg)
        }
    }
}

/** `em`: a track's tag, uppercase in a hairline box. */
@Composable
private fun Tag(text: String) {
    BasicText(
        text.uppercase(Locale.ROOT),
        Modifier.height(TagHeight).border(1.dp, TagLine, VelvetShapes.badge).padding(horizontal = TagInset),
        style = VelvetTheme.typography.player.tag,
        maxLines = 1,
    )
}
