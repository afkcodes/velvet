package codes.afk.velvet.feature.detail

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.isWatched
import java.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Something the viewer does to the title itself: My List, and what "⋯" offers. Each carries what it acts on. */
@Immutable
internal sealed interface TitleAction {
    /** Add the title to My List, or take it off. */
    data object ToggleMyList : TitleAction

    /** Watch the trailer, outside the app: [youtubeId] is the meta's (checked to be a well-formed id). */
    data class WatchTrailer(val youtubeId: String) : TitleAction

    /** Play [videoId] from the beginning, forgetting where the viewer stopped in it. */
    data class StartOver(val videoId: String) : TitleAction

    /** Mark [videoIds] watched: a movie, or the episodes of [season] that are out and not yet watched. */
    data class MarkWatched(val videoIds: ImmutableList<String>, val season: Int? = null) : TitleAction

    /** Forget that the movie [videoId] was watched. */
    data class MarkUnwatched(val videoId: String) : TitleAction

    /** Take the title off Continue Watching, by forgetting where the viewer stopped in [videoId]. */
    data class RemoveFromContinue(val videoId: String) : TitleAction
}

/**
 * What "⋯" offers for [detail], in order: the trailer when the meta names one; Start over when Play resumes; for a
 * movie Mark watched (or unwatched once it is), for a series Mark this season watched ([season] is the one shown) while
 * any of its episodes out is not; and Remove from Continue Watching while the title is in it (its latest video is not
 * finished).
 */
internal fun menuOf(
    detail: MetaDetail,
    progress: List<WatchProgress>,
    target: PlayTarget?,
    season: Int?,
    now: Instant,
): ImmutableList<TitleAction> {
    val byVideo = progress.associateBy { it.videoId }
    val latest = progress.maxWithOrNull(compareBy({ it.updatedAt }, { it.videoId }))
    return listOfNotNull(
            detail.trailerYoutubeId?.let(TitleAction::WatchTrailer),
            target?.takeIf { it.resumes }?.let { TitleAction.StartOver(it.videoId) },
            if (detail.type == ContentType.Series) seasonWatched(detail, byVideo, season, now)
            else movieWatched(detail.id, byVideo[detail.id]),
            latest?.takeUnless { it.isWatched }?.let { TitleAction.RemoveFromContinue(it.videoId) },
        )
        .toImmutableList()
}

private fun movieWatched(id: String, progress: WatchProgress?): TitleAction =
    if (progress?.isWatched == true) TitleAction.MarkUnwatched(id)
    else TitleAction.MarkWatched(listOf(id).toImmutableList())

private fun seasonWatched(
    detail: MetaDetail,
    byVideo: Map<String, WatchProgress>,
    season: Int?,
    now: Instant,
): TitleAction? {
    val left =
        numberedEpisodes(detail)
            .filter { it.season == season && it.isOut(now) && byVideo[it.video.id]?.isWatched != true }
            .map { it.video.id }
    return if (left.isEmpty()) null else TitleAction.MarkWatched(left.toImmutableList(), season)
}
