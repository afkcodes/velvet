package codes.afk.velvet.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.PictureZoom
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.ui.sources.SourceFilter
import kotlinx.coroutines.flow.StateFlow

/** What the viewer can do with the controls themselves: show them, open panels, lock the screen. */
@Stable
internal interface ControlsActions {
    /** A tap on the picture. */
    fun onToggleControls()

    /** Any touch or key on the controls: they stay, and the wait to hide starts again. */
    fun onInteraction()

    fun onOpenPanel(panel: PlayerPanel)

    /** The way back of a panel opened from another: that one again (a panel opened by itself closes). */
    fun onPanelBack()

    fun onClosePanel()

    fun onToggleStats()

    fun onLock()

    /** The lock is pressed on the locked screen: holding it for [UNLOCK_HOLD_MILLIS] unlocks. */
    fun onUnlockPressed()

    /** The lock is let go before the hold was over. */
    fun onUnlockReleased()

    /** The phone's player went into its picture-in-picture window ([on]) or came back to full screen. */
    fun onPictureInPicture(on: Boolean)
}

/** What the viewer can do with the list of sources: choose another release of what plays. */
@Stable
internal interface SourcesActions {
    /** Shows the releases of [filter]. */
    fun onSourceFilter(filter: SourceFilter)

    /** Plays the release of the row [key] at the same second; the one playing only closes the panel. */
    fun onChooseSource(key: String)

    /** A finger, or a key of the remote, is on the list: it stays as it is until the panel opens again. */
    fun onSourcesTouched()

    /** No add-on had it, or none answered: asks them again. */
    fun onAskSourcesAgain()
}

/** What the viewer can do with the playback: play, seek, choose tracks, try again, choose another release. */
@Stable
internal interface TransportActions : SourcesActions {
    fun onTogglePlayPause()

    fun onSeekBy(deltaMs: Long)

    /** The scrub bar is being dragged: the controls stay until [onScrubEnd], which seeks to [positionMs]. */
    fun onScrubStart()

    fun onScrubEnd(positionMs: Long)

    /** On the resume prompt: plays from the saved place. */
    fun onResume()

    /** On the resume prompt, or at any time: plays from the beginning. */
    fun onStartOver()

    fun onRetry()

    fun onSelectAudio(id: TrackId)

    /** [id] is null for "Off". */
    fun onSelectSubtitle(id: TrackId?)

    /**
     * Plays from where [jump] goes: the start of a chapter of the list (and the list goes), of the next one (nothing in
     * the last), or of the one playing (of the one before it within its first seconds).
     */
    fun onChapter(jump: ChapterJump)
}

/** What the viewer can do at the moments the player offers something: a failed release, the next episode, a list. */
@Stable
internal interface MomentActions {
    /** After a failure: plays the release that was chosen to follow, from where it stopped. */
    fun onPlayAlternative()

    /** The up-next card's Play, or "Keep watching" before the next episode. */
    fun onPlayNext()

    /** The up-next card's "Watch credits": stays on this episode, and the countdown is off. */
    fun onWatchCredits()

    /** "Still watching?": yes, play the next episode; the count starts over. */
    fun onKeepWatching()

    /** "Still watching?": no. The player stays paused where it is; the screen leaves. */
    fun onStopWatching()

    /** The no-sound notice's "Keep watching": the film goes on silent and the notice stays away for this video. */
    fun onKeepWatchingSilent()

    /** Skip intro or recap: to the end of the chapter the playhead is in. */
    fun onSkip()

    /** The step down's pill: the lighter release offered plays from where the film is. */
    fun onStepDown()

    /** In the episodes panel: plays [videoId] in the best release. */
    fun onPlayEpisode(videoId: String)

    fun onSelectSeason(season: Int)
}

/** How the film plays, looks and sounds: speed, picture fit, sleep timer, delays, night mode and dialogue boost. */
@Stable
internal interface TuningActions {
    fun onSetSpeed(speed: Float)

    fun onSetFit(fit: PictureFit)

    fun onSetSleep(choice: SleepChoice)

    /** Moves the audio delay by [steps] of [DELAY_STEP_MS] (negative: earlier). */
    fun onNudgeAudioDelay(steps: Int)

    /** Moves the subtitle delay by [steps] of [DELAY_STEP_MS] (negative: earlier). */
    fun onNudgeSubtitleDelay(steps: Int)

    /** Night mode: loud scenes evened out. Kept for the device. */
    fun onSetNightMode(on: Boolean)

    /** Dialogue boost: voices clearer over music and effects. Kept for the device. */
    fun onSetDialogueBoost(on: Boolean)
}

/** The touch language of the picture. */
@Stable
internal interface GestureActions {
    /** A single tap on [side]: shows or hides the controls, or goes on with the jump a double tap began. */
    fun onTap(side: ScreenSide)

    /** A double tap on [side]: jumps [SEEK_STEP_MS] that way, and each tap after it adds the same. */
    fun onDoubleTap(side: ScreenSide)

    /** A swipe changed the brightness or the volume to [level] (0 to 1): the indicator shows it. */
    fun onLevelChange(kind: LevelKind, level: Float)
}

/** What leaves the player. The position is saved first. */
@Stable
internal interface LeaveActions {
    /** There is nothing to play here (the process was restarted): show the title's sources. */
    fun onChooseAnother()

    fun onBack()
}

/** What the player asks of the window it is in. */
@Stable
internal interface WindowActions {
    /** The phone's top row: the film goes into its picture-in-picture window. */
    fun onPictureInPicture()
}

/**
 * Everything the viewer can do on the player, as the screens call it, in groups. The route hands the ViewModel's own
 * models, the app's navigation and the activity's picture-in-picture window ([window]: null on TV and where the device
 * has none, and then there is no button for it) to it; a test hands recorders.
 */
@Stable
internal class PlayerActions(
    val controls: ControlsActions,
    val transport: TransportActions,
    val moments: MomentActions,
    val tuning: TuningActions,
    val gestures: GestureActions,
    val leave: LeaveActions,
    val window: WindowActions? = null,
) {
    /** "Choose another", wherever it stands: the sources, over the film. */
    fun openSources() = controls.onOpenPanel(PlayerPanel.Sources)
}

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

    /** The video itself, laid on the screen as [fit] says, or where [zoom] holds it. */
    @Composable fun Video(fit: PictureFit, modifier: Modifier)

    /** Holds the video between Fit and Fill, for the phone's pinch; nothing holds it on TV. */
    val zoom: PictureZoom

    /**
     * The video's picture as glass over it sees it: a small copy of the latest frame where the video stands, taken a
     * few times a second only while [wanted] (glass is shown). For a backdrop to record; on screen the video is there.
     */
    @Composable fun Still(wanted: Boolean, modifier: Modifier)

    /** Whether [Still] has a picture; until it has, or where the video cannot be copied, glass over it is solid. */
    val stillReady: Boolean

    /** Glass may be about to come (a finger is down on the film): have [Still] copy the picture now, ahead of it. */
    fun prepareStill()
}
