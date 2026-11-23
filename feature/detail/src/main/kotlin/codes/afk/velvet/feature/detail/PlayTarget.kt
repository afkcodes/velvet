package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.isInProgress
import codes.afk.velvet.core.model.isWatched
import codes.afk.velvet.core.ui.continueFraction
import codes.afk.velvet.core.ui.continueLabel
import codes.afk.velvet.core.ui.episodeOf
import java.time.Instant

/** Season 0 holds a series' specials. */
internal const val SPECIALS = 0

/** An episode of a series with its season and number, from the add-on or else from its id (`tt0903747:2:5`). */
internal class Numbered(val video: Video, val season: Int, val number: Int) {
    /** Out by [now]: released then or before, or with no date (the add-on lists it, so it is taken as out). */
    fun isOut(now: Instant): Boolean = video.released?.let { !it.isAfter(now) } ?: true
}

/** A series' episodes in order, specials included; videos without a season and a number are left out. */
internal fun numberedEpisodes(detail: MetaDetail): List<Numbered> =
    detail.videos
        .mapNotNull { video ->
            val fromId = episodeOf(video.id)
            val season = video.season ?: fromId?.first
            val number = video.episode ?: fromId?.second
            if (season != null && number != null) Numbered(video, season, number) else null
        }
        .sortedWith(compareBy({ it.season }, { it.number }))

/**
 * What Play plays: [videoId] (the movie, or an episode of a series, [episode]) and, when the viewer stopped in it,
 * [progress]. It is Resume when that progress is in progress. [isStart] is true when it is where a series starts, which
 * needs no saying.
 */
internal data class PlayTarget(
    val videoId: String,
    val episode: Numbered?,
    val progress: WatchProgress?,
    val isStart: Boolean = false,
) {
    val resumes: Boolean
        get() = progress?.isInProgress == true
}

/**
 * What Play plays for [detail], given the viewer's [progress] in its videos. A movie plays itself, resuming where the
 * viewer stopped. A series resumes the episode the viewer was last in; after one they finished it plays the next that
 * is out and not watched; with nothing watched, or nothing left, it plays the first episode that is out. Specials never
 * decide where a series goes on. Null when a series has no episode out.
 */
internal fun playTargetOf(detail: MetaDetail, progress: List<WatchProgress>, now: Instant): PlayTarget? {
    val byVideo = progress.associateBy { it.videoId }
    return if (detail.type == ContentType.Series) {
        Episodes(numberedEpisodes(detail).filter { it.season != SPECIALS }, byVideo, now).target()
    } else {
        PlayTarget(detail.id, episode = null, byVideo[detail.id])
    }
}

/** A series' numbered episodes ([regular], specials left out) and the viewer's progress in them, at [now]. */
private class Episodes(
    private val regular: List<Numbered>,
    private val byVideo: Map<String, WatchProgress>,
    private val now: Instant,
) {
    /** The episode last in, if unfinished; else the next one after it; else the start. */
    fun target(): PlayTarget? {
        val (episode, watched) = lastWatched() ?: return start()
        return if (watched.isWatched) next(after = episode) ?: start()
        else PlayTarget(episode.video.id, episode, watched)
    }

    private fun lastWatched(): Pair<Numbered, WatchProgress>? =
        regular
            .mapNotNull { episode -> byVideo[episode.video.id]?.let { episode to it } }
            .maxWithOrNull(compareBy({ (_, watched) -> watched.updatedAt }, { (episode, _) -> episode.video.id }))

    /** The first episode that is out: where the series starts. */
    private fun start(): PlayTarget? = regular.firstOrNull { it.isOut(now) }?.let { targetOf(it, isStart = true) }

    /** The first episode after [after] that is out and not watched. */
    private fun next(after: Numbered): PlayTarget? =
        regular
            .dropWhile { it !== after }
            .drop(1)
            .firstOrNull { it.isOut(now) && byVideo[it.video.id]?.isWatched != true }
            ?.let { targetOf(it, isStart = false) }

    private fun targetOf(episode: Numbered, isStart: Boolean) =
        PlayTarget(episode.video.id, episode, byVideo[episode.video.id], isStart)
}

/**
 * The Play button for [target]: "Resume" with the line "S2, E3 · 31 min left" (or "31 min left" for a movie) and how
 * far in, or "Play" with "Up next · S2, E4" when the episode it plays is not the series' start.
 */
internal fun playUiOf(target: PlayTarget): PlayUi {
    val progress = target.progress
    if (progress != null && target.resumes) {
        return PlayUi(
            videoId = target.videoId,
            label = RESUME,
            line = continueLabel(progress).ifEmpty { null },
            progress = continueFraction(progress).takeIf { progress.duration.isPositive() },
        )
    }
    val episode = target.episode?.takeUnless { target.isStart }
    return PlayUi(
        target.videoId,
        PLAY,
        line = episode?.let { "$UP_NEXT · S${it.season}, E${it.number}" },
        progress = null,
    )
}

private const val PLAY = "Play"
private const val RESUME = "Resume"
private const val UP_NEXT = "Up next"
