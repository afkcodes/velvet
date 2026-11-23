package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.isInProgress
import codes.afk.velvet.core.model.isWatched
import kotlin.time.Duration

/**
 * A card the viewer long-pressed (a long OK on TV): the [title] it shows, and whether it sits in Continue Watching,
 * which is what offers "Remove from Continue Watching".
 */
public data class CardSubject(val title: WatchedTitle, val inContinue: Boolean = false)

/** The menu of one card: the title it is about and what can be done with it, in the order it is listed. */
public data class CardMenu(val title: WatchedTitle, val actions: List<CardAction>)

/** One thing the viewer can do with a card. Choosing it is either a [Go] (the screen navigates) or an [Edit]. */
public sealed interface CardAction {
    /** Leaves the screen: the host (a screen's route) opens the title or the stream list. */
    public sealed interface Go : CardAction

    /** Changes what Velvet remembers; [CardActions.perform] does it. */
    public sealed interface Edit : CardAction

    /** Resume [videoId], the movie or episode the viewer stopped in. */
    public data class Resume(val type: ContentType, val videoId: String) : Go

    /** Play a title they have not started: a movie, or a series' first episode (the host works out which). */
    public data class Play(val type: ContentType, val titleId: String) : Go

    /** Play the episode that follows the one in progress. */
    public data class PlayNext(val type: ContentType, val videoId: String) : Go

    /** Open the page of the title. */
    public data class GoToTitle(val type: ContentType, val titleId: String) : Go

    public data class AddToList(val title: WatchedTitle) : Edit

    public data class RemoveFromList(val type: ContentType, val titleId: String) : Edit

    /** Mark [videoId] watched; [duration] is its known length, or zero. */
    public data class MarkWatched(val title: WatchedTitle, val videoId: String, val duration: Duration) : Edit

    /** Forget that [videoId] was watched or started. */
    public data class MarkUnwatched(val videoId: String) : Edit

    /** Take the title off Continue Watching by forgetting where it stopped in [videoId]. */
    public data class RemoveFromContinue(val videoId: String) : Edit
}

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
