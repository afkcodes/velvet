package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MS_PER_MINUTE = 60_000L

/**
 * The sleep timer, part of the tuning the screen shows ([TuningUi.sleep], with the minutes left): after a time it
 * pauses, and "end of the episode" ends with the episode. It tells the engine nothing but the pause.
 */
internal class SleepTimer(
    private val controller: PlayerController,
    private val local: MutableStateFlow<Local>,
    private val scope: CoroutineScope,
) {
    private var sleeping: Job? = null

    private fun change(transform: (TuningUi) -> TuningUi) = local.update { it.copy(tuning = transform(it.tuning)) }

    /** Sets the timer to [choice], starting a timed one's count again. */
    fun set(choice: SleepChoice) {
        sleeping?.cancel()
        change { it.copy(sleep = choice, sleepMinutesLeft = choice.durationMs()?.let(::minutesLeft)) }
        val total = choice.durationMs() ?: return
        sleeping = scope.launch { countDown(total) }
    }

    /** Ends the "end of the episode" timer when the episode has ended. */
    suspend fun clearAtTheEnd() {
        controller.state
            .map { it.status == PlaybackStatus.Ended }
            .distinctUntilChanged()
            .collect { ended ->
                if (ended && local.value.tuning.sleep == SleepChoice.EndOfEpisode) set(SleepChoice.Off)
            }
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
}
