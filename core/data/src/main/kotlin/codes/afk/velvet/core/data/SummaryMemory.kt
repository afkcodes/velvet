package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaSummary
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/** How many summaries are kept in memory: a few screens of titles, which a viewer moves back and forth over. */
internal const val SUMMARIES_KEPT = 300

/** How long a summary is kept in memory; after it, the cache is read again (and the add-ons asked once it expired). */
internal val SUMMARY_KEPT_FOR: Duration = Duration.ofMinutes(30)

/** How long "nobody can say" is kept, so a title no add-on answers for is not asked about at every turn. */
internal val NO_SUMMARY_KEPT_FOR: Duration = Duration.ofMinutes(1)

private const val LOAD_FACTOR = 0.75f

/** A title, and the video of it, that a summary is asked about. */
internal data class SummaryKey(val type: ContentType, val id: String, val videoId: String?)

/** What is remembered of a title: its summary, or null when nobody could say; kept [until] then. */
internal class Remembered(val summary: MetaSummary?, val until: Instant)

/**
 * The summaries of titles kept in memory, and the requests for them under way. Callers asking about the same title at
 * once share one request, which runs apart from them and is given up when the last of them stops waiting: a card and a
 * hero asking together ask once, and a hero whose focus has moved on leaves no request behind.
 */
internal class SummaryMemory(private val clock: Clock, private val scope: CoroutineScope) {
    // Guards both maps. Nothing suspends while it is held, so a plain monitor is enough.
    private val lock = Any()

    /** Least recently asked first; the oldest goes when there are too many. */
    private val kept =
        object : LinkedHashMap<SummaryKey, Remembered>(SUMMARIES_KEPT, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<SummaryKey, Remembered>?): Boolean =
                size > SUMMARIES_KEPT
        }

    private val asking = HashMap<SummaryKey, Asking>()

    /** What is remembered of [key] and still kept; null when nothing is. */
    fun remembered(key: SummaryKey): Remembered? =
        synchronized(lock) { kept[key]?.takeIf { clock.instant() < it.until } }

    /** Keeps [summary] (null: nobody could say) as what is known of [key]. */
    fun remember(key: SummaryKey, summary: MetaSummary?) {
        val keptFor = if (summary == null) NO_SUMMARY_KEPT_FOR else SUMMARY_KEPT_FOR
        synchronized(lock) { kept[key] = Remembered(summary, clock.instant() + keptFor) }
    }

    /** Forgets what is kept of title [id], whatever video it was asked with: its detail has just been fetched anew. */
    fun forget(type: ContentType, id: String) {
        synchronized(lock) { kept.keys.removeAll { it.type == type && it.id == id } }
    }

    /** The summary of [key]: remembered, else what [load] finds, shared by everyone asking at once and remembered. */
    suspend fun get(key: SummaryKey, load: suspend () -> MetaSummary?): MetaSummary? {
        val request =
            synchronized(lock) {
                kept[key]
                    ?.takeIf { clock.instant() < it.until }
                    ?.let {
                        return it.summary
                    }
                asking.getOrPut(key) { Asking(scope.async { load().also { remember(key, it) } }) }.also { it.waiting++ }
            }
        try {
            return request.answer.await()
        } finally {
            synchronized(lock) {
                if (--request.waiting == 0) {
                    if (asking[key] === request) asking.remove(key)
                    request.answer.cancel()
                }
            }
        }
    }

    /** A request under way and how many callers wait for it. */
    private class Asking(val answer: Deferred<MetaSummary?>) {
        var waiting = 0
    }
}
