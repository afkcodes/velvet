package codes.afk.velvet.feature.player.ui.tv

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.artShade
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SEEK_STEP_MS
import codes.afk.velvet.feature.player.TvKeyAction
import codes.afk.velvet.feature.player.tvKeyAction
import codes.afk.velvet.feature.player.ui.AudioPanel
import codes.afk.velvet.feature.player.ui.BufferingIndicator
import codes.afk.velvet.feature.player.ui.ChapterPanel
import codes.afk.velvet.feature.player.ui.ErrorPanel
import codes.afk.velvet.feature.player.ui.PreparingNote
import codes.afk.velvet.feature.player.ui.ResumePill
import codes.afk.velvet.feature.player.ui.Scrubber
import codes.afk.velvet.feature.player.ui.StatsOverlay
import codes.afk.velvet.feature.player.ui.StepDownNote
import codes.afk.velvet.feature.player.ui.SubtitleOverlay
import codes.afk.velvet.feature.player.ui.TrackPanel
import codes.afk.velvet.feature.player.ui.TvNote
import codes.afk.velvet.feature.player.ui.words

// The shades hold the words under them (the title's 100 dp, the transport's 150 up to the chapter line) and then ease
// out, so the film between them stays as it is: their stops (`ArtShades.TvPlayerTop`, `TvPlayerBottom`) are for these.
private val TopShadeHeight = 170.dp
private val BottomShadeHeight = 260.dp
private val BottomLift = 132.dp

/** A panel's foot stands at least this far up from the screen's: over the seek bar, whose line is at 106. */
private val PanelFoot = 112.dp

/** While the controls are up, subtitles that keep clear of them stand at least this far up, over the scrub bar. */
private val SubtitleClearance = 160.dp
private val PanelEdge = VelvetSpacing.tvEdge

/**
 * The player on TV, driven by the remote. With the controls hidden every key shows them, Left and Right seek and OK
 * plays and pauses ([tvKeyAction]); with them shown the arrows move between the buttons, and holding OK on a jump goes
 * to the previous or next chapter. Up goes to the buttons that open the subtitles, the audio, the chapters, the
 * playback info and the sources. Back closes the panel, then the controls, then leaves (the route handles it). Focus is
 * explicit: on Play when the controls appear, on the screen itself when they go.
 */
@Composable
internal fun PlayerTvScreen(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    val wantTracks = remember { WantTracks() }
    val panelOpen = state.panel != PlayerPanel.None
    val controlsShown = state.controlsVisible
    val targets = remember { FocusTargets() }
    val root = targets.root
    ControlsFocus(state, wantTracks, targets)
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("screen:player")
            .focusRequester(root)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (val action = tvKeyAction(event.key, controlsShown, panelOpen)) {
                    null -> {
                        if (controlsShown && !panelOpen) actions.controls.onInteraction()
                        false
                    }
                    else -> {
                        wantTracks.value = action == TvKeyAction.ShowControlsOnTracks
                        handle(action, actions)
                        true
                    }
                }
            }
            .focusable()
    ) {
        Box(Modifier.fillMaxSize().backLeavesFocusWhereItIs()) {
            live.Video(state.tuning.fit, Modifier.fillMaxSize())
            SubtitleOverlay(
                live,
                state.subtitleStyle,
                FormFactor.Tv,
                clearance = if (controlsShown) SubtitleClearance else 0.dp,
            )
            AnimatedVisibility(
                visible = controlsShown,
                enter = fadeIn(tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing)),
                exit = fadeOut(tween(VelvetMotion.FastMillis)),
            ) {
                TvControls(state, live, actions, targets)
            }
            Overlays(state, actions, targets)
            TvSources(state, actions)
        }
    }
}

/**
 * Compose takes the remote's Back as a move of focus out of the focused control's group ([FocusDirection.Exit]), and
 * the screen itself, which holds focus while the controls are hidden, is a parent that can take it: Back would only
 * move focus onto the screen, eaten there, and the system would never see the press. Focus never leaves what is on the
 * screen that way, so every Back goes on to the route's handler (or an open panel's); focus sent to the screen when the
 * controls go is not a Back and still moves.
 */
private fun Modifier.backLeavesFocusWhereItIs(): Modifier = focusProperties {
    onExit = { if (requestedFocusDirection == FocusDirection.Exit) cancelFocusChange() }
}
    .focusGroup()

private fun handle(action: TvKeyAction, actions: PlayerActions) {
    when (action) {
        TvKeyAction.SeekBack -> actions.transport.onSeekBy(-SEEK_STEP_MS)
        TvKeyAction.SeekForward -> actions.transport.onSeekBy(SEEK_STEP_MS)
        TvKeyAction.TogglePlay -> actions.transport.onTogglePlayPause()
        TvKeyAction.ShowControls,
        TvKeyAction.ShowControlsOnTracks -> Unit
    }
    // Every key is a touch: it shows the controls and starts the wait to hide them again.
    actions.controls.onInteraction()
}

/** Where focus goes when the controls appear: the track buttons after Up, Play otherwise. */
@Stable
private class WantTracks {
    var value by mutableStateOf(false)
}

/**
 * The places focus is sent to: the screen itself, Play and the first of the track buttons; the button that opens the
 * sources (the bottom row's, or the failure's "Choose another release" while that stands in its place); and the step
 * down's offer, which Up from the buttons reaches.
 */
@Stable
internal class FocusTargets {
    val root = FocusRequester()
    val play = FocusRequester()
    val tracks = FocusRequester()
    val sources = FocusRequester()
    val stepDown = FocusRequester()
}

/**
 * What the chapter line says while one of the transport's chapter buttons has focus: what it does (a string's id). Null
 * while none of them has.
 */
@Stable
internal class ChapterHint {
    @get:StringRes var text: Int? by mutableStateOf(null)
}

/** The panel that was open last, whose button focus goes back to. Plain: an effect writes it. */
private class LastPanel(var panel: PlayerPanel = PlayerPanel.None)

/**
 * Focus follows the controls: onto Play (or the track buttons after Up) when they appear or a failure is over, onto the
 * screen when they go, and back onto the button that opened the sources when their panel closes. A failure takes focus
 * itself, onto its first button.
 */
@Composable
private fun ControlsFocus(state: PlayerUiState, wantTracks: WantTracks, targets: FocusTargets) {
    val controlsShown = state.controlsVisible
    val failed = state.playback is PlaybackUi.Failed
    val last = remember { LastPanel() }
    LaunchedEffect(controlsShown, state.panel, failed) {
        val closed = last.panel
        last.panel = state.panel
        when {
            state.panel != PlayerPanel.None -> Unit
            closed == PlayerPanel.Sources -> {
                // A frame later, when the panel has let focus go.
                withFrameNanos {}
                targets.sources.requestFocus()
            }
            failed -> Unit
            controlsShown -> {
                (if (wantTracks.value) targets.tracks else targets.play).requestFocus()
                wantTracks.value = false
            }
            else -> targets.root.requestFocus()
        }
    }
}

@Composable
private fun BoxScope.Overlays(state: PlayerUiState, actions: PlayerActions, targets: FocusTargets) {
    val playback = state.playback
    if (!state.controlsVisible) {
        when (playback) {
            is PlaybackUi.Starting -> BufferingIndicator(playback.percent, Modifier.align(Alignment.Center))
            is PlaybackUi.Buffering -> BufferingIndicator(playback.percent, Modifier.align(Alignment.Center))
            PlaybackUi.Preparing -> PreparingNote(Modifier.align(Alignment.Center))
            else -> Unit
        }
    }
    // The stats reach down to the transport's top and no further, and scroll inside that.
    state.stats?.let {
        StatsOverlay(
            it,
            Modifier.align(Alignment.TopEnd).padding(end = PanelEdge, top = VelvetSpacing.xxl * 2, bottom = BottomLift),
        )
    }
    state.resume?.let {
        ResumePill(
            it.position,
            actions.transport::onResume,
            actions.transport::onStartOver,
            Modifier.align(Alignment.BottomStart).padding(start = PanelEdge, bottom = BottomLift + VelvetSpacing.sm),
        )
    }
    Note(
        state,
        actions,
        targets.stepDown,
        Modifier.align(Alignment.BottomStart).padding(start = PanelEdge, bottom = BottomLift + VelvetSpacing.sm),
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

@Composable
private fun TvControls(state: PlayerUiState, live: PlayerLive, actions: PlayerActions, targets: FocusTargets) {
    val failed = state.playback is PlaybackUi.Failed
    val hint = remember { ChapterHint() }
    Box(Modifier.fillMaxSize().testTag("player:controls")) {
        Shade(top = true)
        if (!failed) Shade(top = false)
        Title(state, Modifier.align(Alignment.TopStart).padding(start = PanelEdge, top = VelvetSpacing.xxl))
        if (!failed) {
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = PanelEdge, vertical = VelvetSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            ) {
                // The chapter line stands over the seek bar, as close to its times as the bar's own height allows.
                Column {
                    if (state.chapters.list.isNotEmpty()) TvChapterLine(state.chapters, hint)
                    Scrubber(live, state.chapters.list)
                }
                TvBottomRow(state, actions, targets, hint)
            }
        }
    }
}

/**
 * The shade under the title ([top]) or under the transport: dark enough under every word that it reads at AA over a
 * frame of pure white, then eased out into the film.
 */
@Composable
private fun BoxScope.Shade(top: Boolean) {
    Box(
        Modifier.fillMaxWidth()
            .height(if (top) TopShadeHeight else BottomShadeHeight)
            .align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
            .artShade(
                if (top) ShadeEdge.Top else ShadeEdge.Bottom,
                if (top) ArtShades.TvPlayerTop else ArtShades.TvPlayerBottom,
            )
    )
}

@Composable
private fun Title(state: PlayerUiState, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs)) {
        BasicText(state.title, style = typography.pageTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        state.episode?.let { BasicText(it, style = typography.cardTitle.copy(color = VelvetColors.fg2)) }
    }
}
