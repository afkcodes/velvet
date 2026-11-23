package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.watchProgress
import codes.afk.velvet.core.testing.watchedTitle
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

// Invented titles, episodes and releases for the title page's tests. Nothing here is a real link or address.

internal val Now: Instant = FixedClock.DEFAULT_START

internal fun daysFromNow(days: Long): Instant = Now.plusSeconds(days * 86_400)

internal fun movie(id: String = "tt1", name: String = "Dune: Part Two"): MetaDetail =
    metaDetail(id, name, ContentType.Movie)
        .copy(
            background = "https://img.example.net/$id-bg.jpg",
            logo = "https://img.example.net/$id-logo.png",
            releaseInfo = "2024",
            runtime = "167 min",
            imdbRating = 8.4,
            genres = listOf("Adventure", "Drama"),
            directors = listOf("Denis Villeneuve"),
            cast = listOf("Timothée Chalamet", "Zendaya", "Rebecca Ferguson", "Javier Bardem"),
            writers = listOf("Denis Villeneuve", "Jon Spaihts"),
            description = "Paul Atreides unites with the Fremen.",
        )

/** An episode [season]x[number] of series [id], out [releasedDaysAgo] days ago (negative: in the future). */
internal fun episode(id: String, season: Int, number: Int, releasedDaysAgo: Long = 30): Video =
    Video(
        id = "$id:$season:$number",
        title = "Episode title $season.$number",
        season = season,
        episode = number,
        released = daysFromNow(-releasedDaysAgo),
        thumbnail = "https://img.example.net/$id-$season-$number.jpg",
        overview = "What happens in $season.$number.",
    )

/** Series [id] with [seasons] seasons of [perSeason] episodes, all out, plus [extra] videos. */
internal fun series(
    id: String = "tt5",
    seasons: Int = 2,
    perSeason: Int = 3,
    extra: List<Video> = emptyList(),
): MetaDetail =
    metaDetail(id, "Severance", ContentType.Series)
        .copy(
            releaseInfo = "2022–",
            runtime = "49 min",
            imdbRating = 8.6,
            genres = listOf("Drama", "Mystery", "Sci-Fi"),
            cast = listOf("Adam Scott", "Britt Lower", "Zach Cherry"),
            videos = (1..seasons).flatMap { s -> (1..perSeason).map { e -> episode(id, s, e) } } + extra,
        )

internal fun seriesProgress(
    videoId: String,
    position: Duration,
    duration: Duration = 50.minutes,
    minutesAgo: Long = 0,
): WatchProgress =
    watchProgress(
        videoId = videoId,
        title = watchedTitle(videoId.substringBefore(':'), ContentType.Series),
        position = position,
        duration = duration,
        updatedAt = Now.minusSeconds(minutesAgo * 60),
    )

/** A release whose name and description say what it is, the way debrid add-ons write them. */
internal fun release(
    name: String,
    description: String? = null,
    url: String = "https://cdn.example.net/fake/$name.mkv",
): Stream = stream(name, url = url).copy(description = description)

internal fun answered(addon: Addon, vararg streams: Stream): AddonResponse<List<Stream>> =
    AddonResponse(addon, Outcome.Success(streams.toList()))

internal fun failed(addon: Addon, error: DomainError = DomainError.Timeout): AddonResponse<List<Stream>> =
    AddonResponse(addon, Outcome.Failure(error))

internal fun results(
    vararg answers: AddonResponse<List<Stream>>,
    pending: List<Addon> = emptyList(),
    details: SearchDetails = SearchDetails.NotConfigured,
): StreamResults = StreamResults(AddonResponses(answers.toList(), pending), details)
