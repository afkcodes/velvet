package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.Release
import codes.afk.velvet.core.data.StartMarks
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import codes.afk.velvet.core.ui.fileSizeOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * When a release fails: says why in one sentence, finds the next best release (the ranking's first that is not the one
 * that failed) and keeps it ready, so that "Play this one" continues from where it stopped. The failed release's link
 * and the next one's never leave this class: the state holds only what they are called.
 */
internal class FailureModel(
    private val request: PlayerRequest,
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
) {
    private var alternative: Release? = null
    private var stoppedAtMs = 0L

    /** Follows the engine's status for as long as it is collected: a failure is explained, a recovery clears it. */
    suspend fun run() {
        // A refused link that is still being mended by itself is no failure yet (see LinkRecoveryModel).
        combine(controller.state.map { (it.status as? PlaybackStatus.Error)?.error }, local.map { it.linkStage }) {
                error,
                stage ->
                error?.takeUnless(stage::recovers)
            }
            .distinctUntilChanged()
            .collectLatest { error ->
                if (error == null) clear() else explain(error)
            }
    }

    private fun clear() {
        alternative = null
        local.update { it.copy(failure = null) }
    }

    private suspend fun explain(error: PlaybackError) {
        val playing = session.playing.value ?: return
        val kind = error.toKind()
        val source = sourceOf(playing.choice.release)
        stoppedAtMs = controller.currentPositionMs()
        val resumeAt = timeLabel(stoppedAtMs)
        if (!kind.offersAnotherRelease) {
            publish(FailureUi(kind, failureMessage(kind, source, hasNext = false), null, searching = false, resumeAt))
            return
        }
        publish(FailureUi(kind, failureMessage(kind, source, hasNext = false), null, searching = true, resumeAt))
        val found = services.releases.alternativeTo(request.type, playing.videoId, playing.choice.stream.source)
        alternative = found
        val next = found?.let {
            AlternativeUi(releaseUiOf(it), it.name, fileSizeOf(it.sizeBytes))
        }
        publish(
            FailureUi(kind, failureMessage(kind, source, hasNext = next != null), next, searching = false, resumeAt)
        )
    }

    private fun publish(failure: FailureUi) = local.update { it.copy(failure = failure) }

    /** Plays the release that was kept ready, from where the failed one stopped. */
    fun playAlternative() {
        val release = alternative ?: return
        val asked = StartMarks.at(services.time.markNow())
        scope.launch {
            val playing = session.playing.value ?: return@launch
            val playback = services.preferences.preferences.first().playback
            session.begin(
                release.toChosen(playing.videoId, playing.choice.title, playback, asked),
                playing.videoId,
                StartAt.Position(stoppedAtMs),
            )
        }
    }
}
