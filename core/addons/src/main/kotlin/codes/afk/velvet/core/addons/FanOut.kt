package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/** What [addon] answered. A failure is an answer too: the screen shows "No answer from X" for it. */
public data class AddonResponse<out T>(val addon: Addon, val outcome: Outcome<T>)

/**
 * Everything known so far about a request sent to several add-ons: who has answered and who is still working.
 * [answered] and [pending] are both in display order (AIOStreams first, then the user's order).
 */
public data class AddonResponses<out T>(val answered: List<AddonResponse<T>>, val pending: List<Addon>) {
    /** True when every add-on has answered or timed out. */
    val isComplete: Boolean
        get() = pending.isEmpty()
}

/** Runs [block], or reports [DomainError.Timeout] when it takes longer than [timeout]. */
internal suspend fun <T> withDeadline(timeout: Duration, block: suspend () -> Outcome<T>): Outcome<T> =
    withTimeoutOrNull(timeout) { block() } ?: Outcome.Failure(DomainError.Timeout)

/**
 * Asks every add-on at once, at most [maxConcurrent] at a time, giving each [timeout] from the moment its request
 * starts. Emits a snapshot each time one answers, so one slow or failing add-on never holds up the others. AIOStreams
 * is placed first; everyone else keeps the order given. With no add-ons it emits one complete, empty snapshot. Stopping
 * the collector cancels requests still in flight.
 */
internal fun <T> fanOut(
    addons: List<Addon>,
    timeout: Duration,
    maxConcurrent: Int,
    onAnswer: (Addon, Outcome<T>, Duration) -> Unit = { _, _, _ -> },
    fetch: suspend (Addon) -> Outcome<T>,
): Flow<AddonResponses<T>> = flow {
    val ordered = addons.sortedByDescending { it.isAiostreams }
    val outcomes = MutableList<Outcome<T>?>(ordered.size) { null }
    if (ordered.isEmpty()) emit(snapshot(ordered, outcomes))
    coroutineScope {
        val arrivals = Channel<IndexedValue<Outcome<T>>>(Channel.UNLIMITED)
        startRequests(ordered, timeout, maxConcurrent, onAnswer, fetch, arrivals)
        repeat(ordered.size) {
            val (index, outcome) = arrivals.receive()
            outcomes[index] = outcome
            emit(snapshot(ordered, outcomes))
        }
    }
}

private fun <T> CoroutineScope.startRequests(
    addons: List<Addon>,
    timeout: Duration,
    maxConcurrent: Int,
    onAnswer: (Addon, Outcome<T>, Duration) -> Unit,
    fetch: suspend (Addon) -> Outcome<T>,
    arrivals: Channel<IndexedValue<Outcome<T>>>,
) {
    val slots = Semaphore(maxConcurrent)
    addons.forEachIndexed { index, addon ->
        launch {
            val outcome = slots.withPermit {
                val started = TimeSource.Monotonic.markNow()
                withDeadline(timeout) { fetch(addon) }.also { onAnswer(addon, it, started.elapsedNow()) }
            }
            arrivals.send(IndexedValue(index, outcome))
        }
    }
}

private fun <T> snapshot(ordered: List<Addon>, outcomes: List<Outcome<T>?>): AddonResponses<T> =
    AddonResponses(
        answered = ordered.indices.mapNotNull { i -> outcomes[i]?.let { AddonResponse(ordered[i], it) } },
        pending = ordered.indices.filter { outcomes[it] == null }.map { ordered[it] },
    )
