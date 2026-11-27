package codes.afk.velvet.core.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A start that hears nothing from its link is a refused link, not an endless wait. Each [start] (a prepare, a retry)
 * gives the link [withinMs]; when it is up and the start is still [waiting] for its first byte, [onSilent] is called.
 * The clock runs on [scope], so a test moves it with virtual time.
 */
internal class AnswerWatch(
    private val scope: CoroutineScope,
    private val withinMs: Long,
    private val waiting: () -> Boolean,
    private val onSilent: () -> Unit,
) {
    private var clock: Job? = null

    fun start() {
        cancel()
        clock = scope.launch {
            delay(withinMs)
            if (waiting()) onSilent()
        }
    }

    fun cancel() {
        clock?.cancel()
        clock = null
    }
}
