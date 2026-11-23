package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ui.BufferingIndicator
import codes.afk.velvet.feature.player.ui.ErrorPanel
import codes.afk.velvet.feature.player.ui.MenuItem
import codes.afk.velvet.feature.player.ui.MenuPanel
import codes.afk.velvet.feature.player.ui.PreparingNote
import codes.afk.velvet.feature.player.ui.ResumePill
import codes.afk.velvet.feature.player.ui.StatsOverlay
import codes.afk.velvet.feature.player.ui.SubtitleOverlay
import codes.afk.velvet.feature.player.ui.TrackPanel
import kotlinx.collections.immutable.persistentListOf

private const val MENU_STATS = "stats"
private const val MENU_START_OVER = "start-over"
private const val MENU_ANOTHER = "another"
private val PanelMargin = 56.dp
private val StatsTop = 84.dp

/**
 * The player on the phone, full screen in landscape: the video, the subtitles, the touch layer, and over them the
 * controls, the track panels, the stats overlay and what to say when something is wrong. [levels] are the screen's
 * brightness and the volume that the swipes change.
 */
@Composable
internal fun PlayerPhoneScreen(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    levels: LevelControls,
    modifier: Modifier = Modifier,
) {
    val controlsShown = state.controlsVisible && !state.lock.locked
    Box(modifier.fillMaxSize().background(Color.Black).testTag("screen:player")) {
        live.Video(Modifier.fillMaxSize())
        SubtitleOverlay(live, FormFactor.Phone, lift = if (controlsShown) BottomLift else 0.dp)
        if (state.lock.locked) LockedLayer(state.lock, actions) else PhoneGestureLayer(state.gesture, levels, actions)
        AnimatedVisibility(
            visible = controlsShown,
            enter = fadeIn(tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing)),
            exit = fadeOut(tween(VelvetMotion.FastMillis)),
        ) {
            PhoneControls(state, live, actions)
        }
        Overlays(state, actions)
    }
}

/** Subtitles rise this far while the controls are shown: above the scrub bar. */
private val BottomLift = BottomControlsHeight

@Composable
private fun BoxScope.Overlays(state: PlayerUiState, actions: PlayerActions) {
    val safe = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
    PlaybackNotice(state, actions)
    state.stats?.let {
        StatsOverlay(it, safe.align(Alignment.TopStart).padding(start = VelvetSpacing.lg, top = StatsTop))
    }
    state.resume?.let {
        ResumePill(
            it.position,
            FormFactor.Phone,
            actions.transport::onResume,
            actions.transport::onStartOver,
            safe.align(Alignment.BottomStart).padding(start = VelvetSpacing.lg, bottom = ResumeBottom),
        )
    }
    if (state.panel != PlayerPanel.None && !state.lock.locked) Panel(state, actions)
}

/** What to say about the playback itself: that it is loading (when the controls do not say it), or why it stopped. */
@Composable
private fun BoxScope.PlaybackNotice(state: PlayerUiState, actions: PlayerActions) {
    val playback = state.playback
    val controlsSayIt = state.controlsVisible && !state.lock.locked
    when {
        playback is PlaybackUi.Failed ->
            ErrorPanel(
                playback.kind,
                FormFactor.Phone,
                actions.transport::onRetry,
                actions.leave::onChooseAnother,
                Modifier.align(Alignment.Center),
            )
        controlsSayIt -> Unit
        playback is PlaybackUi.Starting -> BufferingIndicator(playback.percent, Modifier.align(Alignment.Center))
        playback is PlaybackUi.Buffering -> BufferingIndicator(playback.percent, Modifier.align(Alignment.Center))
        playback == PlaybackUi.Preparing -> PreparingNote(Modifier.align(Alignment.Center))
    }
}

private val ResumeBottom = BottomControlsHeight + VelvetSpacing.sm

/** The open panel, at the right edge; a tap outside it closes it. */
@Composable
private fun BoxScope.Panel(state: PlayerUiState, actions: PlayerActions) {
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { actions.controls.onClosePanel() } }
            .testTag("player:panel-scrim")
    )
    val modifier =
        Modifier.align(Alignment.CenterEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(end = PanelMargin)
    when (state.panel) {
        PlayerPanel.Audio ->
            TrackPanel(
                R.string.player_audio,
                state.audioTracks,
                FormFactor.Phone,
                { it.id?.let(actions.transport::onSelectAudio) },
                modifier,
            )
        PlayerPanel.Subtitles ->
            TrackPanel(
                R.string.player_subtitles,
                state.subtitleTracks,
                FormFactor.Phone,
                { actions.transport.onSelectSubtitle(it.id) },
                modifier,
            )
        PlayerPanel.Menu -> Menu(state, actions, modifier)
        PlayerPanel.Episodes,
        PlayerPanel.Speed,
        PlayerPanel.Fit,
        PlayerPanel.Sleep,
        PlayerPanel.AudioDelay,
        PlayerPanel.SubtitleDelay,
        PlayerPanel.None -> Unit
    }
}

@Composable
private fun Menu(state: PlayerUiState, actions: PlayerActions, modifier: Modifier = Modifier) {
    val on = stringResource(R.string.player_info_on)
    val off = stringResource(R.string.player_info_off)
    val info = stringResource(R.string.player_info)
    val startOver = stringResource(R.string.player_start_over)
    val another = stringResource(R.string.player_streams)
    val items =
        persistentListOf(
            MenuItem(MENU_STATS, info, if (state.stats != null) on else off),
            MenuItem(MENU_START_OVER, startOver),
            MenuItem(MENU_ANOTHER, another),
        )
    MenuPanel(
        items,
        FormFactor.Phone,
        { key ->
            when (key) {
                MENU_STATS -> actions.controls.onToggleStats()
                MENU_START_OVER -> {
                    actions.transport.onStartOver()
                    actions.controls.onClosePanel()
                }
                else -> actions.leave.onChooseAnother()
            }
        },
        modifier,
    )
}
