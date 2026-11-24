package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.datastore.CachedIntroTimings
import codes.afk.velvet.core.datastore.IntroTimingsStore
import codes.afk.velvet.core.datastore.PreferencesStore
import codes.afk.velvet.core.model.EpisodeRef
import codes.afk.velvet.core.model.IntroTimings
import codes.afk.velvet.core.model.SkipSpan
import codes.afk.velvet.core.network.EpisodeSegments
import codes.afk.velvet.core.network.IntroTimingsSource
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Where the parts of an episode that can be skipped come from, when the file has no chapters for them (ADR 0018). */
public interface IntroTimingsRepository {
    /**
     * What a timing database says can be skipped in the episode [videoId] (`tt…:season:episode`). Nothing for a movie,
     * for an id that is not an IMDb id, while the viewer has it off in Settings, for an episode nobody has timed, and
     * on any failure: this never throws and never takes more than a few seconds, so it can run beside playback.
     */
    public suspend fun timings(videoId: String): IntroTimings
}

/** The longest the database is waited for. The call gives up by itself at the same time; this is the backstop. */
internal val INTRO_TIMINGS_MAX_WAIT = 3.seconds

/** How long timings found are trusted: a community fixes them slowly. */
internal val INTRO_TIMINGS_FRESH_FOR: Duration = Duration.ofDays(7)

/** How long "nobody has timed this" is trusted: someone may have by tomorrow. */
internal val INTRO_TIMINGS_NONE_FRESH_FOR: Duration = Duration.ofDays(1)

/** How old an answer may be and still be used when the database cannot be reached. */
internal val INTRO_TIMINGS_USABLE_ON_ERROR: Duration = Duration.ofDays(30)

/** How many episodes' answers are kept on the device; the ones asked longest ago go first. */
internal const val INTRO_TIMINGS_STORE_SIZE = 300

private const val TAG = "IntroTimings"

internal class DefaultIntroTimingsRepository
@Inject
constructor(
    private val source: IntroTimingsSource,
    private val store: IntroTimingsStore,
    private val preferences: PreferencesStore,
    private val clock: Clock,
    private val logger: Logger,
) : IntroTimingsRepository {
    override suspend fun timings(videoId: String): IntroTimings {
        val episode = EpisodeRef.of(videoId)
        val imdbId = videoId.substringBefore(':')
        val wanted =
            episode != null && IMDB_ID.matches(imdbId) && preferences.preferences.first().playback.findIntroTimings
        return if (wanted) lookUp(imdbId, checkNotNull(episode)) else IntroTimings.None
    }

    private suspend fun lookUp(imdbId: String, episode: EpisodeRef): IntroTimings {
        val key = "$imdbId:${episode.season}:${episode.number}"
        val kept = store.entries.first()[key]
        val now = clock.instant()
        if (kept != null && kept.isFresh(now)) return kept.timings
        val asked = withTimeoutOrNull(INTRO_TIMINGS_MAX_WAIT) { source.episode(imdbId, episode.season, episode.number) }
        return when (asked) {
            is Outcome.Success -> remember(key, asked.value.toTimings(), now)
            Outcome.Failure(DomainError.NotFound) -> remember(key, IntroTimings.None, now)
            // A failure is not remembered: the next play asks again. An old answer is better than none.
            else -> failed(kept, now)
        }
    }

    private suspend fun remember(key: String, timings: IntroTimings, now: Instant): IntroTimings {
        try {
            store.update { entries ->
                val newest = entries - key + (key to CachedIntroTimings(timings, now))
                newest.entries.drop((newest.size - INTRO_TIMINGS_STORE_SIZE).coerceAtLeast(0)).associate {
                    it.key to it.value
                }
            }
        } catch (e: IOException) {
            logger.warn(TAG, "Could not keep the timings of an episode: ${e.javaClass.simpleName}")
        }
        return timings
    }

    private fun failed(kept: CachedIntroTimings?, now: Instant): IntroTimings {
        logger.debug(TAG, "No timings from the database this time")
        val usable = kept != null && Duration.between(kept.at, now) < INTRO_TIMINGS_USABLE_ON_ERROR
        return if (usable) kept.timings else IntroTimings.None
    }
}

private val IMDB_ID = Regex("""tt\d{1,12}""")

/** An answer from the future (the clock went back) can't be trusted. */
private fun CachedIntroTimings.isFresh(now: Instant): Boolean {
    val age = Duration.between(at, now)
    return !age.isNegative && age < if (timings.isEmpty) INTRO_TIMINGS_NONE_FRESH_FOR else INTRO_TIMINGS_FRESH_FOR
}

/** The first timing of each part is the one the most people agree on; the others are for other cuts. */
private fun EpisodeSegments.toTimings() =
    IntroTimings(
        intro.firstOrNull()?.let { SkipSpan(it.startMs, it.endMs) },
        recap.firstOrNull()?.let { SkipSpan(it.startMs, it.endMs) },
    )
