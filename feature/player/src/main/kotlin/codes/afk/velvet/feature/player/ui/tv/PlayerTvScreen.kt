package codes.afk.velvet.feature.player.ui.tv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvCircleIconButton
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SEEK_STEP_MS
import codes.afk.velvet.feature.player.TvKeyAction
import codes.afk.velvet.feature.player.tvKeyAction
import codes.afk.velvet.feature.player.ui.BufferingIndicator
import codes.afk.velvet.feature.player.ui.ErrorPanel
import codes.afk.velvet.feature.player.ui.PreparingNote
import codes.afk.velvet.feature.player.ui.ResumePill
import codes.afk.velvet.feature.player.ui.Scrubber
import codes.afk.velvet.feature.player.ui.StatsOverlay
import codes.afk.velvet.feature.player.ui.StepDownNote
import codes.afk.velvet.feature.player.ui.SubtitleOverlay
import codes.afk.velvet.feature.player.ui.TrackPanel

private val ScrimHeight = 150.dp
private val BottomLift = 132.dp

/** While the controls are up, subtitles that keep clear of them stand at least this far up, over the scrub bar. */
private val SubtitleClearance = 160.dp
private val PanelEdge = VelvetSpacing.tvEdge

/**
 * The player on TV, driven by the remote. With the controls hidden every key shows them, Left and Right seek and OK
 * plays and pauses ([tvKeyAction]); with them shown the arrows move between the buttons. Up goes to the buttons that
 * open the subtitles, the audio and the playback info. Back closes the panel, then the controls, then leaves (the route
 * handles it). Focus is explicit: on Play when the controls appear, on the screen itself when they go.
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
    ControlsFocus(controlsShown, panelOpen, wantTracks, targets)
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
        Overlays(state, actions, targets.stepDown)
    }
}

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
 * The places focus is sent to: the screen itself, Play and the first of the track buttons; and the step down's offer,
 * which Up from the buttons reaches.
 */
@Stable
private class FocusTargets {
    val root = FocusRequester()
    val play = FocusRequester()
    val tracks = FocusRequester()
    val stepDown = FocusRequester()
}

/**
 * Focus follows the controls: onto Play (or the track buttons after Up) when they appear, onto the screen when they go.
 */
@Composable
private fun ControlsFocus(controlsShown: Boolean, panelOpen: Boolean, wantTracks: WantTracks, targets: FocusTargets) {
    LaunchedEffect(controlsShown, panelOpen) {
        when {
            panelOpen -> Unit
            controlsShown -> {
                (if (wantTracks.value) targets.tracks else targets.play).requestFocus()
                wantTracks.value = false
            }
            else -> targets.root.requestFocus()
        }
    }
}

@Composable
private fun BoxScope.Overlays(state: PlayerUiState, actions: PlayerActions, stepDownFocus: FocusRequester) {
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
    // Where Resume's pill stands, over the controls: the two never show at once (a step down needs the film playing).
    state.stepDown?.let {
        StepDownNote(
            it,
            actions.moments::onStepDown,
            stepDownFocus,
            Modifier.align(Alignment.BottomStart).padding(start = PanelEdge, bottom = BottomLift + VelvetSpacing.sm),
        )
    }
    if (playback is PlaybackUi.Failed) {
        ErrorPanel(
            playback.kind,
            actions.transport::onRetry,
            actions.leave::onChooseAnother,
            Modifier.align(Alignment.Center),
        )
    }
    Panel(state, actions)
}

@Composable
private fun BoxScope.Panel(state: PlayerUiState, actions: PlayerActions) {
    val modifier = Modifier.align(Alignment.CenterEnd).padding(end = PanelEdge)
    when (state.panel) {
        PlayerPanel.Audio ->
            TrackPanel(
                R.string.player_audio,
                state.audioTracks,
                { it.id?.let(actions.transport::onSelectAudio) },
                modifier,
            )
        PlayerPanel.Subtitles ->
            TrackPanel(
                R.string.player_subtitles,
                state.subtitleTracks,
                { actions.transport.onSelectSubtitle(it.id) },
                modifier,
            )
        PlayerPanel.Menu,
        PlayerPanel.Episodes,
        PlayerPanel.Speed,
        PlayerPanel.Fit,
        PlayerPanel.Sleep,
        PlayerPanel.AudioDelay,
        PlayerPanel.SubtitleDelay,
        PlayerPanel.About,
        PlayerPanel.None -> Unit
    }
}

@Composable
private fun TvControls(state: PlayerUiState, live: PlayerLive, actions: PlayerActions, targets: FocusTargets) {
    val failed = state.playback is PlaybackUi.Failed
    Box(Modifier.fillMaxSize().testTag("player:controls")) {
        Scrim(top = true)
        if (!failed) Scrim(top = false)
        Title(state, Modifier.align(Alignment.TopStart).padding(start = PanelEdge, top = VelvetSpacing.xxl))
        if (!failed) {
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = PanelEdge, vertical = VelvetSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            ) {
                Scrubber(live)
                BottomRow(state, actions, targets)
            }
        }
    }
}

@Composable
private fun BoxScope.Scrim(top: Boolean) {
    val colors = listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
    Box(
        Modifier.fillMaxWidth()
            .height(ScrimHeight)
            .align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
            .background(Brush.verticalGradient(if (top) colors else colors.reversed()))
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

/**
 * The transport on the left, and the buttons that open the subtitles, the audio, the info and the stream list. While
 * the step down is offered, Up from any of them goes to its button above.
 */
@Composable
private fun BottomRow(state: PlayerUiState, actions: PlayerActions, targets: FocusTargets) {
    val offered = state.stepDown?.offered == true
    Row(
        Modifier.focusProperties { if (offered) up = targets.stepDown },
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvCircleIconButton(
            RemixIcon.SeekBack,
            stringResource(R.string.player_seek_back),
            { actions.transport.onSeekBy(-SEEK_STEP_MS) },
            Modifier.testTag("player:seek-back"),
        )
        val label = stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play)
        TvCircleIconButton(
            if (state.isPlaying) RemixIcon.Pause else RemixIcon.Play,
            label,
            actions.transport::onTogglePlayPause,
            Modifier.focusRequester(targets.play).testTag("player:play-pause"),
            ButtonStyle.Primary,
        )
        TvCircleIconButton(
            RemixIcon.SeekForward,
            stringResource(R.string.player_seek_forward),
            { actions.transport.onSeekBy(SEEK_STEP_MS) },
            Modifier.testTag("player:seek-forward"),
        )
        Spacer(Modifier.weight(1f))
        TvButton(
            state.subtitleLabel,
            { actions.controls.onOpenPanel(PlayerPanel.Subtitles) },
            Modifier.focusRequester(targets.tracks).testTag("player:open-subtitles"),
            icon = RemixIcon.Captions,
        )
        TvButton(
            state.audioLabel?.substringBefore(" · ") ?: stringResource(R.string.player_audio),
            { actions.controls.onOpenPanel(PlayerPanel.Audio) },
            Modifier.testTag("player:open-audio"),
            icon = RemixIcon.Audio,
        )
        TvButton(
            stringResource(R.string.player_info),
            actions.controls::onToggleStats,
            Modifier.testTag("player:info"),
            icon = RemixIcon.Info,
        )
        TvButton(
            stringResource(R.string.player_streams),
            actions.leave::onChooseAnother,
            Modifier.testTag("player:another"),
            icon = RemixIcon.Layers,
        )
    }
}
