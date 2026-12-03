package codes.afk.velvet.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.PictureZoom
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerSurface
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.core.playback.VideoFrames
import codes.afk.velvet.core.playback.VideoStill
import codes.afk.velvet.feature.player.ui.phone.PhonePlayerWindow
import codes.afk.velvet.feature.player.ui.phone.PictureInPictureEffects
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.phone.rememberLevelControls
import codes.afk.velvet.feature.player.ui.phone.rememberPictureInPictureWindow
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import codes.afk.velvet.feature.player.ui.tv.TvPlayerWindow
import kotlinx.coroutines.flow.StateFlow

/**
 * How the picture eases to its new size when the bars in a film's frame become known (Fit takes them off the screen):
 * Nav's spring, which pages are pushed on. Critically damped, so the picture never overshoots into a crop.
 */
private val PictureMotion = Feels.Nav.progress()

/**
 * The player's picture, position and subtitles as the ViewModel's controller has them. With [frames] (the phone, whose
 * controls are glass over the film) the picture is copied for the glass while it is wanted; the TV's controls are not
 * glass, so it has none.
 */
private class ControllerLive(
    override val progress: StateFlow<PlaybackProgress>,
    override val cues: StateFlow<SubtitleCues>,
    private val controller: PlayerController,
    private val frames: VideoFrames?,
) : PlayerLive {
    override val zoom = PictureZoom()

    @Composable
    override fun Video(fit: PictureFit, modifier: Modifier) {
        PlayerSurface(controller, modifier, fit, frames, PictureMotion, zoom)
    }

    @Composable
    override fun Still(wanted: Boolean, modifier: Modifier) {
        val frames = frames ?: return
        SideEffect { frames.wanted = wanted }
        VideoStill(frames, modifier)
    }

    override val stillReady: Boolean
        get() = frames?.ready == true

    override fun prepareStill() {
        frames?.prepare()
    }
}

private fun PlayerViewModel.live(frames: VideoFrames?) = ControllerLive(progressFlow, cues, surface, frames)

/** Leaving writes the position first, so it is there when the viewer comes back. */
private class Leave(
    private val leaveAfterSaving: (then: () -> Unit) -> Unit,
    private val navigation: PlayerNavigation,
) : LeaveActions {
    override fun onChooseAnother() = leaveAfterSaving(navigation.onChooseAnother)

    override fun onBack() = leaveAfterSaving(navigation.onBack)
}

/**
 * The player on the phone: landscape and full screen, with touch gestures. [resume] says the viewer already chose to
 * resume (see `Player.resume`).
 */
@Composable
public fun PlayerPhoneRoute(
    type: String,
    videoId: String,
    title: String,
    resume: Boolean,
    navigation: PlayerNavigation,
    modifier: Modifier = Modifier,
) {
    PlayerPhone(PlayerRequest(ContentType(type), videoId, title, resume), navigation, modifier)
}

/** The player on TV, driven by the remote. [resume] as on the phone. */
@Composable
public fun PlayerTvRoute(
    type: String,
    videoId: String,
    title: String,
    resume: Boolean,
    navigation: PlayerNavigation,
    modifier: Modifier = Modifier,
) {
    PlayerTv(PlayerRequest(ContentType(type), videoId, title, resume), navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun PlayerPhone(
    request: PlayerRequest,
    navigation: PlayerNavigation,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = playerViewModel(request),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val live = remember(viewModel) { viewModel.live(VideoFrames()) }
    val pip = rememberPictureInPictureWindow()
    val actions =
        remember(viewModel, navigation, pip) {
            PlayerActions(
                viewModel.controls,
                viewModel.transport,
                viewModel.moments,
                viewModel.tuning,
                viewModel.gestures,
                Leave(viewModel::onLeave, navigation),
                window = pip,
            )
        }
    PhonePlayerWindow()
    PictureInPictureEffects(pip, state, actions)
    PlayerEffects(state, actions, tv = false, onStop = viewModel::onStopped)
    PlayerPhoneScreen(state, live, actions, rememberLevelControls(), modifier)
}

@Composable
internal fun PlayerTv(
    request: PlayerRequest,
    navigation: PlayerNavigation,
    modifier: Modifier = Modifier,
    viewModel: PlayerViewModel = playerViewModel(request),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val live = remember(viewModel) { viewModel.live(frames = null) }
    val actions =
        remember(viewModel, navigation) {
            PlayerActions(
                viewModel.controls,
                viewModel.transport,
                viewModel.moments,
                viewModel.tuning,
                viewModel.gestures,
                Leave(viewModel::onLeave, navigation),
            )
        }
    TvPlayerWindow(state.videoFrame)
    PlayerEffects(state, actions, tv = true, onStop = viewModel::onStopped)
    PlayerTvScreen(state, live, actions, modifier)
}

/**
 * What the route does beside drawing: the stream list when there is nothing to play, pause and save when the screen
 * goes to the background, and Back, which closes the panel, then (on TV) the controls, then leaves.
 */
@Composable
private fun PlayerEffects(state: PlayerUiState, actions: PlayerActions, tv: Boolean, onStop: () -> Unit) {
    val noStream = state.playback == PlaybackUi.NoStream
    LaunchedEffect(noStream) { if (noStream) actions.leave.onChooseAnother() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP, onEvent = onStop)
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = true,
        onBackCompleted = {
            when {
                state.panel != PlayerPanel.None -> actions.controls.onClosePanel()
                tv && state.controlsVisible -> actions.controls.onToggleControls()
                else -> actions.leave.onBack()
            }
        },
    )
}

@Composable
private fun playerViewModel(request: PlayerRequest): PlayerViewModel =
    hiltViewModel<PlayerViewModel, PlayerViewModel.Factory>(creationCallback = { it.create(request) })
