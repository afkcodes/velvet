package codes.afk.velvet.core.ui

import codes.afk.velvet.core.model.WatchProgress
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

/** "31 min left" or "1 h 04 min left", rounded up; null when the duration is unknown or the video is finished. */
public fun timeLeftLabel(position: Duration, duration: Duration): String? {
    if (duration <= Duration.ZERO) return null
    val minutes = ceil((duration - position).inWholeSeconds / SECONDS_PER_MINUTE).toInt()
    return if (minutes <= 0) null else "${minutesLabel(minutes)} left"
}

/**
 * What a continue-watching card says under the title, as the prototype does: "S2 · E5 · 31 min left" for an episode, "1
 * h 04 min left" for a movie. A part that is not known is left out, so an empty label means there is nothing to add.
 */
public fun continueLabel(progress: WatchProgress): String =
    listOfNotNull(
            episodeOf(progress.videoId)?.let { (season, episode) -> "S$season · E$episode" },
            timeLeftLabel(progress.position, progress.duration),
        )
        .joinToString(" · ")

/** How far into the video the user is, 0 to 1; zero when the duration is unknown. */
public fun continueFraction(progress: WatchProgress): Float {
    val total = progress.duration.inWholeMilliseconds
    return if (total <= 0) 0f else (progress.position.inWholeMilliseconds.toFloat() / total).coerceIn(0f, 1f)
}
