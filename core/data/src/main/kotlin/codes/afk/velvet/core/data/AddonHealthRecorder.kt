package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonCallObserver
import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.datastore.AddonHealthStore
import codes.afk.velvet.core.model.AddonCall
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.HEALTH_WINDOW_DAYS
import java.io.IOException
import java.time.Clock
import java.time.Duration as JavaDuration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "AddonHealth"

/** The calls kept for one add-on, newest last: enough for a week of ordinary use, small enough to rewrite quickly. */
internal const val MAX_CALLS_PER_ADDON = 200

/** Calls that come together (a Home refresh asks every add-on at once) are written together, after this wait. */
internal val FLUSH_DELAY: Duration = 2.seconds

/**
 * Keeps the rolling record of how each add-on answers (what its own page shows). Every request the app sends to an
 * add-on reaches [onCall]; the calls are gathered for a moment and written in one go, so a burst of requests is one
 * write of a small file. It sees add-ons by key only.
 */
@Singleton
internal class AddonHealthRecorder
@Inject
constructor(
    private val store: AddonHealthStore,
    private val clock: Clock,
    @IoDispatcher dispatcher: CoroutineDispatcher,
    private val logger: Logger,
) : AddonCallObserver {
    private val pending = Channel<Pair<AddonKey, AddonCall>>(Channel.UNLIMITED)

    init {
        CoroutineScope(SupervisorJob() + dispatcher).launch {
            for (first in pending) {
                delay(FLUSH_DELAY)
                val batch = buildList {
                    add(first)
                    while (true) add(pending.tryReceive().getOrNull() ?: break)
                }
                write(batch)
            }
        }
    }

    override fun onCall(addon: AddonKey, answered: Boolean, elapsed: Duration) {
        pending.trySend(addon to AddonCall(clock.instant(), answered, elapsed))
    }

    private suspend fun write(batch: List<Pair<AddonKey, AddonCall>>) {
        try {
            store.update { it.withCalls(batch, clock.instant()) }
        } catch (_: IOException) {
            // Losing a few samples of a statistic is not worth more than a line saying so.
            logger.warn(TAG, "The record of how add-ons answered could not be saved")
        }
    }
}

/**
 * This record with [batch] added: each add-on keeps the calls of the last [HEALTH_WINDOW_DAYS] days as of [now], at
 * most [MAX_CALLS_PER_ADDON] of them (the newest), and always at least its latest call, so "connected" is still known
 * for an add-on that was not asked all week.
 */
internal fun Map<AddonKey, List<AddonCall>>.withCalls(
    batch: List<Pair<AddonKey, AddonCall>>,
    now: Instant,
): Map<AddonKey, List<AddonCall>> {
    val added = batch.groupBy({ it.first }, { it.second })
    val windowStart = now.minus(JavaDuration.ofDays(HEALTH_WINDOW_DAYS))
    return (keys + added.keys).associateWith { key ->
        val all = (this[key].orEmpty() + added[key].orEmpty()).sortedBy { it.at }
        all.filter { it.at >= windowStart }.ifEmpty { all.takeLast(1) }.takeLast(MAX_CALLS_PER_ADDON)
    }
}
