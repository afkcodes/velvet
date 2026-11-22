package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.summarizeQuality
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.SearchResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** The longest the add-ons are waited for; what has arrived by then is summed up. */
internal val QUALITY_MAX_WAIT = 20.seconds

/** How many videos' answers are kept: the hero pager's few titles, many times over. */
internal const val QUALITY_CACHE_SIZE = 48

private const val LOAD_FACTOR = 0.75f

@Singleton
internal class DefaultQualityRepository
@Inject
constructor(
    private val streams: StreamRepository,
    private val subtitles: SubtitleRepository,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : QualityRepository {
    // Guards both maps. Nothing suspends while it is held, so a plain monitor is enough.
    private val lock = Any()

    /** The answers, least recently asked first; the oldest goes when there are too many. */
    private val known =
        object : LinkedHashMap<String, QualitySummary>(QUALITY_CACHE_SIZE, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, QualitySummary>?): Boolean =
                size > QUALITY_CACHE_SIZE
        }

    /** The requests under way, by video, for callers who ask while one is running. */
    private val running = mutableMapOf<String, CompletableDeferred<Answer>>()

    override suspend fun quality(type: ContentType, videoId: String): QualitySummary? {
        val key = "${type.value}:$videoId"
        return when (val claim = claim(key)) {
            is Claim.Known -> claim.summary
            is Claim.Asking -> ask(key, claim.answer, type, videoId)
            is Claim.Waiting ->
                when (val answer = claim.answer.await()) {
                    is Answer.Done -> answer.summary
                    // The caller that was asking was cancelled before it had an answer: ask again.
                    Answer.Abandoned -> quality(type, videoId)
                }
        }
    }

    private fun claim(key: String): Claim =
        synchronized(lock) {
            val summary = known[key]
            val asked = running[key]
            when {
                summary != null -> Claim.Known(summary)
                asked != null -> Claim.Waiting(asked)
                else -> Claim.Asking(CompletableDeferred<Answer>().also { running[key] = it })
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
            synchronized(lock) {
                running.remove(key, answer)
                if (summary != null) known[key] = summary
            }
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
            latest?.let { summarizeQuality(it.sources.answered, it.details.describedReleases(), subtitled) }
        }

    private suspend fun hasCaptions(type: ContentType, videoId: String): Boolean =
        (subtitles.subtitles(type, videoId) as? Outcome.Success)?.value.orEmpty().values.any { it.isNotEmpty() }

    /** Where a caller stands on a video: answered before, waiting for another caller's request, or the one asking. */
    private sealed interface Claim {
        class Known(val summary: QualitySummary) : Claim

        class Waiting(val answer: Deferred<Answer>) : Claim

        class Asking(val answer: CompletableDeferred<Answer>) : Claim
    }

    /** How a request ended: with an answer, or abandoned because the caller running it was cancelled first. */
    private sealed interface Answer {
        class Done(val summary: QualitySummary?) : Answer

        data object Abandoned : Answer
    }
}

private fun SearchDetails.describedReleases(): List<SearchResult> = (this as? SearchDetails.Loaded)?.results.orEmpty()
