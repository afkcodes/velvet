package codes.afk.velvet.feature.player.ui.tv

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.Waiting
import codes.afk.velvet.feature.player.ui.AudioPanel
import codes.afk.velvet.feature.player.ui.BufferingIndicator
import codes.afk.velvet.feature.player.ui.ChapterPanel
import codes.afk.velvet.feature.player.ui.ErrorPanel
import codes.afk.velvet.feature.player.ui.PreparingNote
import codes.afk.velvet.feature.player.ui.ResumePill
import codes.afk.velvet.feature.player.ui.StatsOverlay
import codes.afk.velvet.feature.player.ui.StepDownNote
import codes.afk.velvet.feature.player.ui.TrackPanel
import codes.afk.velvet.feature.player.ui.TvNote
import codes.afk.velvet.feature.player.ui.words
import codes.afk.velvet.feature.player.waiting

// What stands over the film on TV beside the controls: the waits, the stats, the notes and offers, a failure, the
// panels. The TV mock (`tv-player`) puts the deck 36 up from the foot and 48 in from each side.

/** The overscan-safe edge: the title, the deck and the panels stand this far in. */
internal val PanelEdge = VelvetSpacing.tvEdge

/**
 * How far up the deck reaches with its chapter's chip: 36 to its foot, the buttons' 52, 20, the seek row's 23, 12 and
 * the chip's 26.
 */
internal val DeckTop = 169.dp

/** The seek row's top, where a panel's foot stays clear of the time left under it. */
private val SeekTop = 131.dp

/** The stats stand this far from the top: under the title. */
private val StatsTop = 64.dp

/** A panel's foot stands at least this far up from the screen's: over the seek row. */
private val PanelFoot = SeekTop + VelvetSpacing.s2

/** The notes and offers over the controls stand over the deck. */
private val NoteFoot = DeckTop + VelvetSpacing.s3

@Composable
internal fun BoxScope.Overlays(state: PlayerUiState, actions: PlayerActions, targets: FocusTargets) {
    val playback = state.playback
    // "Getting ready" stays whatever is shown. The buffer's ring stands here while the controls are away, and around
    // Play while they are up (`TvBottomRow`).
    when (val waiting = state.waiting) {
        Waiting.Release -> PreparingNote(Modifier.align(Alignment.Center))
        is Waiting.Buffer ->
            if (!state.controlsVisible) BufferingIndicator(waiting.percent, Modifier.align(Alignment.Center))
        null -> Unit
    }
    // The stats reach down to the transport's top and no further, and scroll inside that.
    state.stats?.let {
        StatsOverlay(
            it,
            Modifier.align(Alignment.TopEnd).padding(end = PanelEdge, top = StatsTop, bottom = SeekTop),
        )
    }
    state.resume?.let {
        ResumePill(
            it.position,
            actions.transport::onResume,
            actions.transport::onStartOver,
            Modifier.align(Alignment.BottomStart).padding(start = PanelEdge, bottom = NoteFoot),
        )
    }
    Note(
        state,
        actions,
        targets.stepDown,
        Modifier.align(Alignment.BottomStart).padding(start = PanelEdge, bottom = NoteFoot),
    )
    if (playback is PlaybackUi.Failed) {
        ErrorPanel(
            playback.kind,
            actions.transport::onRetry,
            actions::openSources,
            targets.sources,
            Modifier.align(Alignment.Center),
        )
    }
    Panel(state, actions)
}

/**
 * The step down's notice or offer, else the note about a placeholder, where Resume's pill stands, over the controls:
 * they never show at once with it, as both need the film playing.
 */
@Composable
private fun Note(
    state: PlayerUiState,
    actions: PlayerActions,
    stepDownFocus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val stepDown = state.stepDown
    val placeholder = state.placeholderNote
    if (stepDown != null) {
        StepDownNote(stepDown, actions.moments::onStepDown, stepDownFocus, modifier)
    } else if (placeholder != null) {
        TvNote(placeholder.words(), modifier.testTag("player:placeholder-note"))
    }
}

@Composable
private fun BoxScope.Panel(state: PlayerUiState, actions: PlayerActions) {
    val modifier = Modifier.align(Alignment.CenterEnd).padding(end = PanelEdge).overTheSeekBar()
    when (state.panel) {
        PlayerPanel.Audio ->
            AudioPanel(
                state.audioTracks,
                state.sound,
                { it.id?.let(actions.transport::onSelectAudio) },
                actions.tuning,
                modifier,
            )
        PlayerPanel.Subtitles ->
            TrackPanel(
                R.string.player_subtitles,
                state.subtitleTracks,
                { actions.transport.onSelectSubtitle(it.id) },
                modifier,
            )
        PlayerPanel.Chapters ->
            ChapterPanel(state.chapters, { actions.transport.onChapter(ChapterJump.To(it)) }, modifier)
        PlayerPanel.Menu,
        PlayerPanel.Episodes,
        PlayerPanel.Speed,
        PlayerPanel.Fit,
        PlayerPanel.Sleep,
        PlayerPanel.AudioDelay,
        PlayerPanel.SubtitleDelay,
        PlayerPanel.About,
        PlayerPanel.Cast,
        // In the side panel of its own (`TvSources`).
        PlayerPanel.Sources,
        PlayerPanel.None -> Unit
    }
}

/**
 * A panel stands centred on the right of the screen ([Alignment.CenterEnd] puts it there); a tall one (the audio
 * panel's tracks with night mode and dialogue boost under them) rises just enough for its foot to stay over the seek
 * bar ([PanelFoot]), and is never taller than the room above it.
 */
private fun Modifier.overTheSeekBar(): Modifier = layout { measurable, constraints ->
    val room = constraints.maxHeight - PanelFoot.roundToPx()
    val placeable = measurable.measure(constraints.copy(maxHeight = room.coerceAtLeast(constraints.minHeight)))
    val foot = (constraints.maxHeight + placeable.height) / 2
    layout(placeable.width, placeable.height) { placeable.place(0, -(foot - room).coerceAtLeast(0)) }
}
