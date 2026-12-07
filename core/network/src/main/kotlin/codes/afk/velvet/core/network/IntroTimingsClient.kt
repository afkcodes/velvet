package codes.afk.velvet.core.network

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl

private const val INTRO_TIMINGS_URL = "https://api.theintrodb.org/v4/media"
private val ImdbId = Regex("""tt\d{1,12}""")

/** A part of an episode the database timed: from [startMs] to [endMs], null when it runs to the end of the video. */
public data class TimedSegment(val startMs: Long, val endMs: Long?)

/** What the database knows of one episode, the best-supported timing of each part first; empty when it knows none. */
public data class EpisodeSegments(val intro: List<TimedSegment>, val recap: List<TimedSegment>)

@Serializable
internal data class TimedSegmentJson(
    @SerialName("start_ms") val startMs: Long? = null,
    @SerialName("end_ms") val endMs: Long? = null,
)

// The service also sends credits and previews, and the series' own ids: Velvet reads the intro and the recap only.
@Serializable
internal data class MediaJson(
    val intro: List<TimedSegmentJson> = emptyList(),
    val recap: List<TimedSegmentJson> = emptyList(),
)

/** Where the timings of an episode come from: a community database, over the network. */
public interface IntroTimingsSource {
    /**
     * What is known of [season] episode [episode] of the series [imdbId]. [DomainError.NotFound] when the database has
     * never heard of the series, which is not the same as knowing no timings: that is a success with empty lists.
     */
    public suspend fun episode(imdbId: String, season: Int, episode: Int): Outcome<EpisodeSegments>
}

/**
 * TheIntroDB (ADR 0018): a community database of where the intro and the recap of an episode are, read by the IMDb id
 * the episode already has. A lookup sends the id, the season and the episode number, over HTTPS, and nothing else: no
 * key, no cookies, no account. [fetcher] sets the headers, so it decides what the service learns of the app.
 */
public class IntroTimingsClient(private val fetcher: HttpFetcher, private val baseUrl: String = INTRO_TIMINGS_URL) :
    IntroTimingsSource {
    override suspend fun episode(imdbId: String, season: Int, episode: Int): Outcome<EpisodeSegments> {
        if (!ImdbId.matches(imdbId) || season < 0 || episode < 0) {
            return Outcome.Failure(DomainError.Parse("Not an episode of a series"))
        }
        val url =
            baseUrl
                .toHttpUrl()
                .newBuilder()
                .addQueryParameter("imdb_id", imdbId)
                .addQueryParameter("season", season.toString())
                .addQueryParameter("episode", episode.toString())
                .build()
        return fetcher.getJson(url.toString(), MediaJson.serializer(), label = "intro.timings").map { it.toSegments() }
    }
}

private fun MediaJson.toSegments() = EpisodeSegments(intro.mapNotNull { it.timed() }, recap.mapNotNull { it.timed() })

/** A missing start is the start of the video; a part that is empty or ends before it starts is nobody's timing. */
private fun TimedSegmentJson.timed(): TimedSegment? {
    val start = startMs ?: 0L
    return if (start < 0 || (endMs != null && endMs <= start)) null else TimedSegment(start, endMs)
}
