package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.isInProgress
import codes.afk.velvet.core.model.isWatched
import codes.afk.velvet.core.ui.continueFraction
import codes.afk.velvet.core.ui.formatRuntime
import codes.afk.velvet.core.ui.timeLeftLabel
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.collections.immutable.toImmutableList

/** Dates as the page writes them; the page's words are English, so its months are too. Release dates are UTC days. */
private val DayInYear = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH).withZone(ZoneOffset.UTC)
private val DayAndYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH).withZone(ZoneOffset.UTC)

/** The day an episode came out as a TV episode card says it (the TV series mock's "18 Nov 2024"). */
private val AiredDay = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH).withZone(ZoneOffset.UTC)

/** "18 Nov 2024", whatever the year. */
internal fun airedOf(day: Instant): String = AiredDay.format(day)

/** "Jan 17" in the year of [now], "Feb 18, 2022" in another. */
internal fun dateOf(day: Instant, now: Instant): String {
    val sameYear = day.atZone(ZoneOffset.UTC).year == now.atZone(ZoneOffset.UTC).year
    return (if (sameYear) DayInYear else DayAndYear).format(day)
}

/**
 * A series' seasons and the episodes of the one shown: [chosen] when the viewer chose one that exists, else [fallback]
 * (the season of what Play plays), else the first season that is not the specials. Null for a movie or a series that
 * lists no numbered episode. Every episode shares the series' runtime, which is what add-ons give.
 */
internal fun episodesOf(
    detail: MetaDetail,
    progress: List<WatchProgress>,
    chosen: Int?,
    fallback: Int?,
    now: Instant,
): EpisodesUi? {
    val bySeason = if (detail.type == ContentType.Series) numberedEpisodes(detail).groupBy { it.season } else emptyMap()
    if (bySeason.isEmpty()) return null
    // The specials come last, so the first season is a numbered one whenever there is one.
    val seasons = bySeason.keys.sortedBy { if (it == SPECIALS) Int.MAX_VALUE else it }
    val shown = listOfNotNull(chosen, fallback).firstOrNull { it in bySeason } ?: seasons.first()
    val byVideo = progress.associateBy { it.videoId }
    val runtime = detail.runtime?.trim()?.takeIf { it.isNotEmpty() }?.let(::formatRuntime)
    return EpisodesUi(
        seasons =
            seasons
                .map { SeasonUi(it, if (it == SPECIALS) "Specials" else "Season $it", bySeason.getValue(it).size) }
                .toImmutableList(),
        season = shown,
        episodes =
            bySeason.getValue(shown).map { episodeUiOf(it, byVideo[it.video.id], runtime, now) }.toImmutableList(),
    )
}

private fun episodeUiOf(episode: Numbered, progress: WatchProgress?, runtime: String?, now: Instant): EpisodeUi {
    val video = episode.video
    return EpisodeUi(
        videoId = video.id,
        number = episode.number,
        // An add-on that gives no title names the video by its id; the number says more than that.
        title = video.title.trim().takeIf { it.isNotEmpty() && it != video.id } ?: "Episode ${episode.number}",
        still = video.thumbnail,
        meta = listOfNotNull(video.released?.let { dateOf(it, now) }, runtime).joinToString(" · ").ifEmpty { null },
        aired = video.released?.let(::airedOf),
        overview = video.overview?.trim()?.takeIf { it.isNotEmpty() },
        progress = progressOf(progress),
        isOut = episode.isOut(now),
    )
}

private fun progressOf(progress: WatchProgress?): EpisodeProgress =
    when {
        progress == null -> EpisodeProgress.Unwatched
        progress.isWatched -> EpisodeProgress.Watched
        progress.isInProgress ->
            EpisodeProgress.InProgress(continueFraction(progress), timeLeftLabel(progress.position, progress.duration))
        else -> EpisodeProgress.Unwatched
    }
