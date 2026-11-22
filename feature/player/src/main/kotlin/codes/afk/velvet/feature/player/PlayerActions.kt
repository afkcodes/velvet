package codes.afk.velvet.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.core.playback.TrackId
import kotlinx.coroutines.flow.StateFlow

/** What the viewer can do with the controls themselves: show them, open panels, lock the screen. */
@Stable
internal interface ControlsActions {
    /** A tap on the picture. */
    fun onToggleControls()

    /** Any touch or key on the controls: they stay, and the wait to hide starts again. */
    fun onInteraction()

    fun onOpenPanel(panel: PlayerPanel)

    fun onClosePanel()

    fun onToggleStats()

    fun onLock()

    fun onUnlock()
}

/** What the viewer can do with the playback: play, seek, choose tracks, try again. */
@Stable
internal interface TransportActions {
    fun onTogglePlayPause()

    fun onSeekBy(deltaMs: Long)

    /** The scrub bar is being dragged: the controls stay until [onScrubEnd], which seeks to [positionMs]. */
    fun onScrubStart()

    fun onScrubEnd(positionMs: Long)

    fun onStartOver()

    fun onRetry()

    fun onSelectAudio(id: TrackId)

    /** [id] is null for "Off". */
    fun onSelectSubtitle(id: TrackId?)
}

/** What leaves the player. The position is saved first. */
@Stable
internal interface LeaveActions {
    /** Show the stream list to pick another release. */
    fun onChooseAnother()

    fun onBack()
}

/**
 * Everything the viewer can do on the player, as the screens call it, in three groups. The route hands the ViewModel's
 * own models and the app's navigation to it; a test hands recorders.
 */
@Stable
internal class PlayerActions(
    val controls: ControlsActions,
    val transport: TransportActions,
    val leave: LeaveActions,
)

/**
 * What changes many times a second, and the picture: kept out of the state so the screen does not recompose with it.
 * Collect [progress] and [cues] in the small composables that draw them, and read the values in draw lambdas.
 */
@Stable
internal interface PlayerLive {
    /** Position, buffer and duration, about four times a second. */
    val progress: StateFlow<PlaybackProgress>

    /** The subtitles to draw now. */
    val cues: StateFlow<SubtitleCues>

    /** The video itself. */
    @Composable fun Video(modifier: Modifier)
}
