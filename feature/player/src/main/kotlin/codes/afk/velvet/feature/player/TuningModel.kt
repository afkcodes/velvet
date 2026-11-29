package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.PlaybackAdjustments
import codes.afk.velvet.core.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * How the film plays, looks and sounds: the speed (kept for the whole session, across episodes), the picture fit and
 * the subtitle delay (kept per title), the audio delay, night mode and dialogue boost (kept per device: they belong to
 * the speakers and the room, not to a film) and the sleep timer ([SleepTimer]). What is kept is read when a video
 * starts and written when the viewer changes it; the controller is told each time.
 */
internal class TuningModel(
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
) : TuningActions {
    private val sleep = SleepTimer(controller, local, scope)

    private val titleId: String?
        get() = session.playing.value?.videoId?.let(::titleIdOf)

    /** Changes the tuning and tells the player what it needs of it: only when the player's part of it changed. */
    private fun change(transform: (TuningUi) -> TuningUi) {
        val before = local.value.tuning
        local.update { it.copy(tuning = transform(it.tuning)) }
        val after = local.value.tuning
        val adjustments = after.toAdjustments()
        if (adjustments != before.toAdjustments()) controller.adjust(adjustments)
    }

    /** Applies what was kept for the title of each video that starts, and for the device. */
    suspend fun run() {
        val device = services.choices.choices.first()
        val test = services.listeningTest.orElse(null)
        change {
            it.copy(
                audioDelayMs = device.audioDelayMs,
                nightMode = device.nightMode,
                dialogueBoost = device.dialogueBoost,
                listeningTest = test?.let { offered -> ListeningTestUi(offered.name, offered.line) },
            )
        }
        session.playing
            .filterNotNull()
            .map { titleIdOf(it.videoId) }
            .distinctUntilChanged()
            .collect { title ->
                val kept = services.choices.choices.first().titles[title]
                change { it.copy(fit = kept?.fit ?: PictureFit.Fit, subtitleDelayMs = kept?.subtitleDelayMs ?: 0) }
            }
    }

    /** Ends the "end of the episode" timer when the episode has ended. */
    suspend fun clearSleepAtTheEnd() = sleep.clearAtTheEnd()

    override fun onSetSpeed(speed: Float) {
        change { it.copy(speed = speed) }
    }

    override fun onSetHandToSystem(on: Boolean) {
        change { it.copy(listeningTest = it.listeningTest?.copy(on = on)) }
    }

    override fun onSetFit(fit: PictureFit) {
        change { it.copy(fit = fit) }
        val title = titleId ?: return
        scope.launch { services.choices.setFit(title, fit) }
    }

    override fun onSetSleep(choice: SleepChoice) = sleep.set(choice)

    override fun onNudgeAudioDelay(steps: Int) {
        val delayMs = delayAfter(local.value.tuning.audioDelayMs, steps)
        change { it.copy(audioDelayMs = delayMs) }
        scope.launch { services.choices.setAudioDelay(delayMs) }
    }

    override fun onNudgeSubtitleDelay(steps: Int) {
        val delayMs = delayAfter(local.value.tuning.subtitleDelayMs, steps)
        change { it.copy(subtitleDelayMs = delayMs) }
        val title = titleId ?: return
        scope.launch { services.choices.setSubtitleDelay(title, delayMs) }
    }

    override fun onSetNightMode(on: Boolean) {
        change { it.copy(nightMode = on) }
        scope.launch { services.choices.setNightMode(on) }
    }

    override fun onSetDialogueBoost(on: Boolean) {
        change { it.copy(dialogueBoost = on) }
        scope.launch { services.choices.setDialogueBoost(on) }
    }
}

/** What the player needs of the tuning. */
private fun TuningUi.toAdjustments() =
    PlaybackAdjustments(
        speed,
        audioDelayMs,
        subtitleDelayMs,
        nightMode = nightMode,
        dialogueBoost = dialogueBoost,
        handMultichannelToSystem = listeningTest?.on == true,
    )
