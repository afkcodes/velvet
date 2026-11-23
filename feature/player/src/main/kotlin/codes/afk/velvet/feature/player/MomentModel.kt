package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What the viewer does at the moments the player offers something. Each is a touch (so "still watching?" starts over)
 * handed to the model that owns the moment.
 */
internal class MomentModel(
    private val controller: PlayerController,
    private val controls: ControlsModel,
    private val failure: FailureModel,
    private val upNext: UpNextModel,
    private val episodes: EpisodesModel,
    private val scope: CoroutineScope,
) : MomentActions {
    override fun onPlayAlternative() {
        controls.touch()
        scope.launch { failure.playAlternative() }
    }

    override fun onPlayNext() {
        controls.touch()
        upNext.playNow()
    }

    override fun onWatchCredits() {
        controls.touch()
        upNext.watchCredits()
    }

    override fun onKeepWatching() {
        controls.touch()
        upNext.answerStillWatching(keep = true)
    }

    override fun onStopWatching() {
        controls.touch()
        upNext.answerStillWatching(keep = false)
    }

    override fun onKeepWatchingSilent() {
        controls.touch()
        controls.local.update { it.copy(silentAccepted = true) }
    }

    override fun onSkipIntro() {
        controls.touch()
        controls.local.value.skipIntro?.let { controller.seekTo(it.targetMs) }
    }

    override fun onPlayEpisode(videoId: String) {
        controls.touch()
        episodes.play(videoId)
    }

    override fun onSelectSeason(season: Int) {
        controls.touch()
        episodes.selectSeason(season)
    }
}
