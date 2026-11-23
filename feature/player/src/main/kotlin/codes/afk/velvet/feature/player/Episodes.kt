package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.WatchProgress
import kotlin.math.ceil
import kotlinx.collections.immutable.toImmutableList

private const val MS_PER_MINUTE = 60_000.0

/** The seasons a series has, in order; specials (season 0) only when there is nothing else. */
internal fun seasonsOf(videos: List<Video>): List<Int> {
    val seasons = videos.mapNotNull { it.season }.distinct().sorted()
    return seasons.filter { it > 0 }.ifEmpty { seasons }
}

/**
 * The episodes of [season], each with how far along it is ([progress] holds what was saved, by video id) and which one
 * is [playingId]. [runtime] is the title's runtime as the add-on states it ("49 min"), the only length a list of
 * episodes can show for those not yet watched.
 */
internal fun episodesUi(
    videos: List<Video>,
    season: Int,
    playingId: String,
    progress: Map<String, WatchProgress>,
    runtime: String?,
): EpisodesUi {
    val rows =
        videos
            .filter { it.season == season }
            .sortedBy { it.episode ?: Int.MAX_VALUE }
            .map { rowOf(it, playingId, progress[it.id], runtime) }
    return EpisodesUi(seasonsOf(videos).toImmutableList(), season, rows.toImmutableList())
}

private fun rowOf(video: Video, playingId: String, saved: WatchProgress?, runtime: String?): EpisodeRowUi {
    val positionMs = saved?.position?.inWholeMilliseconds ?: 0
    val durationMs = saved?.duration?.inWholeMilliseconds ?: 0
    val fraction = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val left = if (durationMs > 0) "${ceil((durationMs - positionMs) / MS_PER_MINUTE).toInt()} min left" else null
    val state = stateOf(video.id == playingId, positionMs, durationMs, fraction)
    val shown = if (state == EpisodeState.Watched) 1f else fraction
    return EpisodeRowUi(
        video.id,
        video.episode,
        video.title,
        video.thumbnail,
        state,
        shown,
        metaOf(state, left, runtime),
    )
}

private fun stateOf(playing: Boolean, positionMs: Long, durationMs: Long, fraction: Float): EpisodeState =
    when {
        playing -> EpisodeState.Playing
        isWatched(positionMs, durationMs) -> EpisodeState.Watched
        fraction > 0f -> EpisodeState.InProgress
        else -> EpisodeState.Unwatched
    }

private fun metaOf(state: EpisodeState, left: String?, runtime: String?): String? =
    when (state) {
        EpisodeState.Playing -> listOfNotNull("Playing", left).joinToString(" · ")
        EpisodeState.InProgress -> left
        EpisodeState.Watched,
        EpisodeState.Unwatched -> runtime
    }
