package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Opens the video again at the second the viewer is at, with the audio and subtitles they chose: the one way the player
 * moves to other media mid-film. A refused link is opened again, or played from its fresh link ([LinkRecoveryModel]); a
 * release the connection can't keep up with gives way to a lighter one ([StepDownModel]). [mark] notes where the viewer
 * is and what they hear and read; [reopen] and [swap] go back there, and once the new media has its tracks the viewer's
 * choices are put back. One move at a time: a new one cancels the last one's putting back.
 */
internal class SameSecond(
    private val controller: PlayerController,
    private val session: PlayerSession,
    private val scope: CoroutineScope,
) {
    private var atMs = 0L
    private var picks: TrackPick? = null
    private var restoring: Job? = null

    /** Notes the second the viewer is at and the tracks playing, for the next [reopen] or [swap]. */
    fun mark() {
        atMs = controller.currentPositionMs()
        picks = trackPickOf(controller.state.value)
    }

    /** Opens what is playing again at the marked second. */
    fun reopen() {
        session.reopen(atMs)
        restoreTracks()
    }

    /** Plays [release] in place of what is playing, from the marked second; [stepDown] as [PlayerSession.swap] says. */
    suspend fun swap(release: Release, stepDown: Boolean = false) {
        session.swap(release, atMs, stepDown)
        restoreTracks()
    }

    /** Once the new media has its tracks, puts the viewer's audio and subtitle choices back. */
    private fun restoreTracks() {
        restoring?.cancel()
        val pick = picks ?: return
        restoring = scope.launch { pick.restoreOn(controller, controller.state.first(PlayerState::isLoaded)) }
    }
}

private fun PlayerState.isLoaded(): Boolean =
    (status == PlaybackStatus.Playing || status == PlaybackStatus.Paused || status == PlaybackStatus.Ready) &&
        (audioTracks.isNotEmpty() || subtitleTracks.isNotEmpty())
