package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.serving
import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.Subtitle
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job

/** How many videos' answers are kept in memory: the few a viewer moves between while choosing what to watch. */
internal const val SUBTITLE_CACHE_SIZE = 16

/** How long an answer is kept: add-ons rarely add a subtitle to a video within the time it takes to choose it. */
internal val SUBTITLES_KEPT_FOR: Duration = Duration.ofMinutes(10)

private const val LOAD_FACTOR = 0.75f

/**
 * The add-ons' subtitles, kept in memory for a while ([SUBTITLES_KEPT_FOR], the last [SUBTITLE_CACHE_SIZE] videos asked
 * about), so a start the title page got ready ahead finds them at once rather than asking every add-on while the player
 * waits. Callers asking about the same video and file at once share one request, which runs apart from them: a page
 * left before the add-ons answered still leaves the answer for the player. A failure is not kept.
 */
@Singleton
internal class DefaultSubtitleRepository
@Inject
constructor(
    private val addons: AddonRepository,
    private val client: AddonClient,
    private val clock: Clock,
    @IoDispatcher io: CoroutineDispatcher,
) : SubtitleRepository {
    private val background = CoroutineScope(SupervisorJob() + io)

    // Guards the answers. Nothing suspends while it is held, so a plain monitor is enough.
    private val lock = Any()

    /** The answers and the requests under way, least recently asked first; the oldest goes when there are too many. */
    private val kept =
        object : LinkedHashMap<Asked, Kept>(SUBTITLE_CACHE_SIZE, LOAD_FACTOR, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Asked, Kept>?): Boolean =
                size > SUBTITLE_CACHE_SIZE
        }

    override suspend fun subtitles(
        type: ContentType,
        videoId: String,
        extras: Map<String, String>,
    ): Outcome<Map<String, List<Subtitle>>> {
        val asked = Asked(type, videoId, extras)
        val answer =
            synchronized(lock) {
                kept[asked]?.takeIf { it.isFresh(clock.instant()) }?.answer
                    ?: background.async { keep(asked) }.also { kept[asked] = Kept(it, clock.instant()) }
            }
        return answer.await()
    }

    /** Asks the add-ons; an answer that is not a success is forgotten once it comes, so the next caller asks again. */
    private suspend fun keep(asked: Asked): Outcome<Map<String, List<Subtitle>>> {
        var answered = false
        try {
            return fetch(asked.type, asked.videoId, asked.extras).also { answered = it is Outcome.Success }
        } finally {
            if (!answered) {
                val request = currentCoroutineContext().job
                synchronized(lock) { if (kept[asked]?.answer === request) kept.remove(asked) }
            }
        }
    }

    private suspend fun fetch(
        type: ContentType,
        videoId: String,
        extras: Map<String, String>,
    ): Outcome<Map<String, List<Subtitle>>> {
        val eligible = addons.addons.first().serving(ResourceKind.Subtitles, type, videoId)
        return merge(eligible.mapParallel { client.subtitles(it, type, videoId, extras) })
    }

    /** What was asked: a video, and the file's details the add-ons match by. */
    private data class Asked(val type: ContentType, val videoId: String, val extras: Map<String, String>)

    /** The answer to a question, or the request still bringing it, and when it was asked. */
    private class Kept(val answer: Deferred<Outcome<Map<String, List<Subtitle>>>>, val at: Instant) {
        fun isFresh(now: Instant): Boolean = Duration.between(at, now) < SUBTITLES_KEPT_FOR
    }
}

/** The subtitles of every add-on that answered, merged; a failure only when there were add-ons and all failed. */
private fun merge(answers: List<Outcome<List<Subtitle>>>): Outcome<Map<String, List<Subtitle>>> {
    val failures = answers.filterIsInstance<Outcome.Failure>()
    return if (answers.isNotEmpty() && failures.size == answers.size) {
        failures.first()
    } else {
        val subtitles = answers.filterIsInstance<Outcome.Success<List<Subtitle>>>().flatMap { it.value }
        Outcome.Success(subtitles.byLanguage())
    }
}

/** Groups by language code, lowercase, in order of first appearance; a link offered twice is kept once. */
private fun List<Subtitle>.byLanguage(): Map<String, List<Subtitle>> {
    val unique = distinctBy { it.url }
    return unique.groupBy { it.language.trim().lowercase() }
}
