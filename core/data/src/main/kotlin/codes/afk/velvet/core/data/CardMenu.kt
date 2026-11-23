package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.isInProgress
import codes.afk.velvet.core.model.isWatched
import kotlin.time.Duration

/**
 * Hands a [CardAction.Go] to the screen's own navigation: every feature has these three, so every feature uses this.
 */
public fun CardAction.Go.dispatch(
    onOpenTitle: (ContentType, String) -> Unit,
    onPlayTitle: (ContentType, String) -> Unit,
    onResume: (ContentType, String) -> Unit,
) {
    when (this) {
        is CardAction.Resume -> onResume(type, videoId)
        is CardAction.PlayNext -> onResume(type, videoId)
        is CardAction.Play -> onPlayTitle(type, titleId)
        is CardAction.GoToTitle -> onOpenTitle(type, titleId)
    }
}

/**
 * The actions for a card, in the order the menu lists them. [latest] is the latest video the viewer played of the title
 * (null when none), [onList] whether the title is in My List, [nextEpisodeId] the episode after [latest] when there is
 * one.
 *
 * - Resume when a video is in progress, else Play; then Go to the title.
 * - Play the next episode: only for an episode in progress that has a following one.
 * - Mark watched, or unwatched when the latest video is finished: for a movie, or an episode they have played.
 * - My List: add, or remove.
 * - Remove from Continue Watching: only on the Continue Watching row, for a video in progress.
 */
internal fun cardActionsOf(
    subject: CardSubject,
    latest: WatchProgress?,
    onList: Boolean,
    nextEpisodeId: String?,
): List<CardAction> {
    val title = subject.title
    val inProgress = latest?.takeIf { it.isInProgress }
    return buildList {
        add(inProgress?.let { CardAction.Resume(title.type, it.videoId) } ?: CardAction.Play(title.type, title.id))
        add(CardAction.GoToTitle(title.type, title.id))
        if (inProgress != null && nextEpisodeId != null) add(CardAction.PlayNext(title.type, nextEpisodeId))
        watchedToggle(title, latest)?.let(::add)
        add(if (onList) CardAction.RemoveFromList(title.type, title.id) else CardAction.AddToList(title))
        if (subject.inContinue && inProgress != null) add(CardAction.RemoveFromContinue(inProgress.videoId))
    }
}

/** Mark watched, or unwatched once the latest video is finished; none for a series nobody has started. */
private fun watchedToggle(title: WatchedTitle, latest: WatchProgress?): CardAction.Edit? {
    val video = latest?.videoId ?: title.id.takeIf { title.type == ContentType.Movie } ?: return null
    return if (latest?.isWatched == true) CardAction.MarkUnwatched(video)
    else CardAction.MarkWatched(title, video, latest?.duration ?: Duration.ZERO)
}
