package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.playback.PlayerState
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Playing this long without an error ends a recovery: the next refused link gets its two tries again. */
private val STABLE_FOR = 5.seconds

/** How far a refused link has been tried again; at most one quiet retry and one re-fetch per failure. */
internal enum class LinkStage {
    /** Nothing tried yet. */
    Fresh,

    /** The same release was prepared again at the same place. */
    Retried,

    /** The add-ons were asked again and the same release now plays from its fresh link. */
    Refetched,

    /** Both tries are used or nothing matched: the failure screen speaks. */
    GaveUp,
}

/** Whether the player is still mending [error] by itself, so the screen should show buffering and not a failure. */
internal fun LinkStage.recovers(error: PlaybackError): Boolean =
    error is PlaybackError.SourceUnavailable && this != LinkStage.GaveUp

/** What the screen is told of the engine's status: a refused link that is being mended is a buffer that is filling. */
internal fun PlaybackStatus.shownAt(stage: LinkStage): PlaybackStatus =
    if (this is PlaybackStatus.Error && stage.recovers(error)) PlaybackStatus.Buffering(0) else this

/**
 * Mends a link that expired or was revoked (a refused link: 401, 403, 404, 410) without the viewer noticing. First the
 * same release is prepared again at the same second (a `/resolve/` link redirects to a fresh debrid link each time it
 * is opened). When that is refused too, the add-ons are asked for the video's streams again and the same release is
 * played from its fresh link. When nothing matches, or that fails as well, the failure screen takes over (see
 * [FailureModel]). Other errors are not touched. The link itself is never logged or kept here.
 */
internal class LinkRecoveryModel(
    private val request: PlayerRequest,
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
) {
    private var atMs = 0L
    private var picks: TrackPick? = null
    private var restoring: Job? = null

    suspend fun run(): Unit = coroutineScope {
        launch { resetWhenStable() }
        controller.state
            .map { (it.status as? PlaybackStatus.Error)?.error as? PlaybackError.SourceUnavailable }
            .distinctUntilChanged()
            .collectLatest { error -> if (error != null) recover() }
    }

    private suspend fun recover() {
        val playing = session.playing.value ?: return
        when (local.value.linkStage) {
            LinkStage.Fresh -> {
                atMs = controller.currentPositionMs()
                picks = trackPickOf(controller.state.value)
                stage(LinkStage.Retried)
                session.reopen(atMs)
                restoreTracks()
            }
            LinkStage.Retried -> {
                val again = services.releases.again(request.type, playing.videoId, playing.choice)
                if (again == null) {
                    stage(LinkStage.GaveUp)
                } else {
                    stage(LinkStage.Refetched)
                    session.swap(again, atMs)
                    restoreTracks()
                }
            }
            LinkStage.Refetched,
            LinkStage.GaveUp -> stage(LinkStage.GaveUp)
        }
    }

    private fun stage(next: LinkStage) = local.update { it.copy(linkStage = next) }

    /** Once the new media has its tracks, puts the viewer's audio and subtitle choices back. */
    private fun restoreTracks() {
        restoring?.cancel()
        val pick = picks ?: return
        restoring = scope.launch { pick.restoreOn(controller, controller.state.first(PlayerState::isLoaded)) }
    }

    private suspend fun resetWhenStable() {
        controller.state
            .map { it.status == PlaybackStatus.Playing }
            .distinctUntilChanged()
            .collectLatest { playing ->
                if (playing) {
                    delay(STABLE_FOR)
                    local.update { if (it.linkStage == LinkStage.Fresh) it else it.copy(linkStage = LinkStage.Fresh) }
                }
            }
    }
}

private fun PlayerState.isLoaded(): Boolean =
    (status == PlaybackStatus.Playing || status == PlaybackStatus.Paused || status == PlaybackStatus.Ready) &&
        (audioTracks.isNotEmpty() || subtitleTracks.isNotEmpty())
