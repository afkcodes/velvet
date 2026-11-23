package codes.afk.velvet.feature.player

import codes.afk.velvet.core.data.titleIdOf
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.PlaybackAdjustments
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MS_PER_MINUTE = 60_000L

/**
 * How the film plays and looks: the speed (kept for the whole session, across episodes), the picture fit and the
 * subtitle delay (kept per title), the audio delay (kept per device) and the sleep timer. What is kept is read when a
 * video starts and written when the viewer changes it; the controller is told each time.
 */
internal class TuningModel(
    private val controller: PlayerController,
    private val services: PlayerServices,
    private val session: PlayerSession,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
) : TuningActions {
    private var sleeping: Job? = null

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

    private fun TuningUi.toAdjustments() = PlaybackAdjustments(speed, audioDelayMs, subtitleDelayMs)

    /** Applies what was kept for the title of each video that starts, and for the device. */
    suspend fun run() {
        val device = services.choices.choices.first().audioDelayMs
        change { it.copy(audioDelayMs = device) }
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
    suspend fun clearSleepAtTheEnd() {
        controller.state
            .map { it.status == PlaybackStatus.Ended }
            .distinctUntilChanged()
            .collect { ended ->
                if (ended && local.value.tuning.sleep == SleepChoice.EndOfEpisode) setSleep(SleepChoice.Off)
            }
    }

    override fun onSetSpeed(speed: Float) {
        change { it.copy(speed = speed) }
    }

    override fun onSetFit(fit: PictureFit) {
        change { it.copy(fit = fit) }
        val title = titleId ?: return
        scope.launch { services.choices.setFit(title, fit) }
    }

    override fun onSetSleep(choice: SleepChoice) = setSleep(choice)

    private fun setSleep(choice: SleepChoice) {
        sleeping?.cancel()
        change { it.copy(sleep = choice, sleepMinutesLeft = choice.durationMs()?.let(::minutesLeft)) }
        val total = choice.durationMs() ?: return
        sleeping = scope.launch { countDown(total) }
    }

    /** Pauses when the time is up. The minutes left are updated at each whole minute. */
    private suspend fun countDown(totalMs: Long) {
        var left = totalMs
        while (left > 0) {
            val untilNextMinute = (left - 1) % MS_PER_MINUTE + 1
            delay(untilNextMinute)
            left -= untilNextMinute
            change { it.copy(sleepMinutesLeft = minutesLeft(left).takeIf { minutes -> minutes > 0 }) }
        }
        controller.pause()
        change { it.copy(sleep = SleepChoice.Off, sleepMinutesLeft = null) }
    }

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
}
