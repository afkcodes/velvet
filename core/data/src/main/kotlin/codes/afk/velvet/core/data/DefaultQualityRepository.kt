package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.summarizeQuality
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.datastore.CachedQuality
import codes.afk.velvet.core.datastore.QualityStore
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.QualitySummary
import java.io.IOException
import java.time.Clock
import java.time.Duration as JavaDuration
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The longest the add-ons are waited for; what has arrived by then is summed up. */
internal val QUALITY_MAX_WAIT = 20.seconds

/** How many videos' answers are kept in memory: the hero pager's few titles, many times over. */
internal const val QUALITY_CACHE_SIZE = 48

/** How many videos' answers are kept on the device; the ones stored longest ago go first. */
internal const val QUALITY_STORE_SIZE = 200

/** How long a stored answer is trusted without asking the add-ons again. */
internal val QUALITY_FRESH_FOR: JavaDuration = JavaDuration.ofHours(24)

private const val LOAD_FACTOR = 0.75f
private const val TAG = "Quality"

@Singleton
internal class DefaultQualityRepository
@Inject
constructor(
    private val streams: StreamRepository,
    private val subtitles: SubtitleRepository,
    private val store: QualityStore,
    private val device: PlaybackCapabilities,
    private val clock: Clock,
    private val logger: Logger,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : QualityRepository {
    /** Where stale answers are asked for again and new ones saved, apart from whoever is asking. */
    private val background = CoroutineScope(SupervisorJob() + defaultDispatcher)

    // Guards both maps. Nothing suspends while it is held, so a plain monitor is enough.
    private val lock = Any()

    /** The answers, least recently asked first; the oldest goes when there are too many. */
    private val known =
        object : LinkedHashMap<String, CachedQuality>(QUALITY_CACHE_SIZE, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedQuality>?): Boolean =
                size > QUALITY_CACHE_SIZE
        }

    /** The requests under way, by video, for callers who ask while one is running. */
    private val running = mutableMapOf<String, CompletableDeferred<Answer>>()

    override suspend fun quality(type: ContentType, videoId: String): QualitySummary? {
        val key = "${type.value}:$videoId"
        recall(key)
        return when (val claim = claim(key)) {
            is Claim.Known -> {
                claim.refresh?.let { refresh -> background.launch { ask(key, refresh, type, videoId) } }
                claim.summary
            }
            is Claim.Asking -> ask(key, claim.answer, type, videoId)
            is Claim.Waiting ->
                when (val answer = claim.answer.await()) {
                    is Answer.Done -> answer.summary
                    // The caller that was asking was cancelled before it had an answer: ask again.
                    Answer.Abandoned -> quality(type, videoId)
                }
        }
    }

    override suspend fun known(type: ContentType, videoId: String): QualitySummary? {
        val key = "${type.value}:$videoId"
        recall(key)
        return synchronized(lock) { known[key]?.summary }
    }

    /** Brings the answer saved on the device for [key] into memory when memory has none, as after a cold start. */
    private suspend fun recall(key: String) {
        if (synchronized(lock) { key in known }) return
        val saved =
            try {
                store.entries.first()[key]
            } catch (_: IOException) {
                logger.warn(TAG, "The saved video qualities could not be read")
                null
            }
        if (saved != null) synchronized(lock) { known.putIfAbsent(key, saved) }
    }

    private fun claim(key: String): Claim =
        synchronized(lock) {
            val kept = known[key]
            val asked = running[key]
            when {
                kept != null && !isStale(kept) -> Claim.Known(kept.summary, refresh = null)
                // A stale answer is still the best there is right now: it is returned, and asked for again behind it.
                kept != null -> Claim.Known(kept.summary, refresh = if (asked == null) begin(key) else null)
                asked != null -> Claim.Waiting(asked)
                else -> Claim.Asking(begin(key))
            }
        }

    private fun begin(key: String): CompletableDeferred<Answer> =
        CompletableDeferred<Answer>().also { running[key] = it }

    private fun isStale(kept: CachedQuality): Boolean =
        JavaDuration.between(kept.at, clock.instant()) >= QUALITY_FRESH_FOR

    private fun save(key: String, entry: CachedQuality) {
        background.launch {
            try {
                store.update { it.withEntry(key, entry) }
            } catch (_: IOException) {
                // The answer is still in memory for the session; only a cold start misses it.
                logger.warn(TAG, "The video quality could not be saved")
            }
        }
    }

    private suspend fun ask(
        key: String,
        answer: CompletableDeferred<Answer>,
        type: ContentType,
        videoId: String,
    ): QualitySummary? {
        try {
            val summary = fetch(type, videoId)
            val entry = summary?.let { CachedQuality(it, clock.instant()) }
            synchronized(lock) {
                running.remove(key, answer)
                if (entry != null) known[key] = entry
            }
            if (entry != null) save(key, entry)
            answer.complete(Answer.Done(summary))
            return summary
        } finally {
            // Cancelled before there was an answer: the callers waiting for this one ask again themselves.
            if (answer.isActive) {
                synchronized(lock) { running.remove(key, answer) }
                answer.complete(Answer.Abandoned)
            }
        }
    }

    /**
     * Streams and subtitles are asked for at once; whatever has not answered within [QUALITY_MAX_WAIT] counts as no.
     */
    private suspend fun fetch(type: ContentType, videoId: String): QualitySummary? =
        withContext(defaultDispatcher) {
            val captions = async { hasCaptions(type, videoId) }
            var latest: StreamResults? = null
            withTimeoutOrNull(QUALITY_MAX_WAIT) {
                streams.streams(type, videoId).collect { latest = it }
                captions.join()
            }
            val subtitled = captions.isCompleted && captions.await()
            captions.cancel()
            latest?.let { summarizeQuality(it.sources.answered, it.details.described, subtitled, device) }
        }

    private suspend fun hasCaptions(type: ContentType, videoId: String): Boolean =
        (subtitles.subtitles(type, videoId) as? Outcome.Success)?.value.orEmpty().values.any { it.isNotEmpty() }

    /**
     * Where a caller stands on a video: has an answer (with [Known.refresh] when it is stale and asked for again),
     * waiting for another caller's request, or the one asking.
     */
    private sealed interface Claim {
        class Known(val summary: QualitySummary, val refresh: CompletableDeferred<Answer>?) : Claim

        class Waiting(val answer: Deferred<Answer>) : Claim

        class Asking(val answer: CompletableDeferred<Answer>) : Claim
    }

    /** How a request ended: with an answer, or abandoned because the caller running it was cancelled first. */
    private sealed interface Answer {
        class Done(val summary: QualitySummary?) : Answer

        data object Abandoned : Answer
    }
}

/** These answers with [entry] for [key] stored last, keeping the [QUALITY_STORE_SIZE] stored most recently. */
internal fun Map<String, CachedQuality>.withEntry(key: String, entry: CachedQuality): Map<String, CachedQuality> =
    (this - key + (key to entry)).entries.toList().takeLast(QUALITY_STORE_SIZE).associate { it.key to it.value }
