package codes.afk.velvet.core.ui

import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaSummary
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.toSummary
import kotlin.math.ceil
import kotlin.time.Duration

private const val SECONDS_PER_MINUTE = 60.0
private const val VIDEO_ID_PARTS = 3

/** The season and episode in a series' video id (`tt0903747:2:5`), or null for a movie or an id of another shape. */
public fun episodeOf(videoId: String): Pair<Int, Int>? {
    val parts = videoId.split(':')
    val season = parts.getOrNull(1)?.toIntOrNull()
    val episode = parts.getOrNull(2)?.toIntOrNull()
    return if (parts.size == VIDEO_ID_PARTS && season != null && episode != null) season to episode else null
}

/** "S2 · E5" for an episode's video id (`tt0903747:2:5`), as the Hanji mocks write it; null for a movie. */
public fun episodeLabel(videoId: String): String? =
    episodeOf(videoId)?.let { (season, episode) -> "S$season · E$episode" }

/** "31 min left" or "1 h 4 min left", rounded up; null when the duration is unknown or the video is finished. */
public fun timeLeftLabel(position: Duration, duration: Duration): String? {
    if (duration <= Duration.ZERO) return null
    val minutes = ceil((duration - position).inWholeSeconds / SECONDS_PER_MINUTE).toInt()
    return if (minutes <= 0) null else "${minutesLabel(minutes)} left"
}

/**
 * What a continue-watching card says under the title, as the Home mock does: "S2 · E5 · 31 min left" for an episode, "1
 * h 4 min left" for a movie. A part that is not known is left out, so an empty label means there is nothing to add.
 */
public fun continueLabel(progress: WatchProgress): String =
    listOfNotNull(episodeLabel(progress.videoId), timeLeftLabel(progress.position, progress.duration))
        .joinToString(" · ")

/** How far into the video the user is, 0 to 1; zero when the duration is unknown. */
public fun continueFraction(progress: WatchProgress): Float = fractionOf(progress.position, progress.duration)

/** How far [position] is into [duration], 0 to 1; zero when the duration is unknown. */
internal fun fractionOf(position: Duration, duration: Duration): Float {
    val total = duration.inWholeMilliseconds
    return if (total <= 0) 0f else (position.inWholeMilliseconds.toFloat() / total).coerceIn(0f, 1f)
}

/**
 * The continue-watching card for something being watched, the same on Home and in the Library. Before the add-on's
 * [detail] arrives it shows the poster the progress remembers; with it, the episode's still (or the title's backdrop).
 */
public fun continueCardOf(progress: WatchProgress, detail: MetaDetail?): ContinueCardModel =
    continueCardOf(progress, detail?.toSummary(progress.videoId))

/**
 * [continueCardOf] from the title's [summary], asked with the video being watched ([MetaSummary.video]): what Home
 * reads, without the title's other episodes.
 */
public fun continueCardOf(progress: WatchProgress, summary: MetaSummary?): ContinueCardModel {
    val title = progress.title
    // Only an episode has a still of its own; a movie shows its backdrop.
    val episode = summary?.video?.takeIf { episodeOf(progress.videoId) != null }
    return ContinueCardModel(
        videoId = progress.videoId,
        titleId = title.id,
        type = title.type,
        name = title.name,
        label = continueLabel(progress),
        timeLeft = timeLeftLabel(progress.position, progress.duration),
        fraction = continueFraction(progress),
        artwork = episode?.thumbnail ?: summary?.background ?: title.poster,
    )
}
