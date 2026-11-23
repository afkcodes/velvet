package codes.afk.velvet.core.model

import kotlin.time.Duration

/**
 * A card the viewer long-pressed (a long OK on TV): the [title] it shows, whether it sits in Continue Watching (which
 * is what offers "Remove from Continue Watching"), and the wide picture it showed ([still], a continue-watching
 * card's), which the menu's head shows in place of the poster.
 */
public data class CardSubject(val title: WatchedTitle, val inContinue: Boolean = false, val still: String? = null)

/**
 * The menu of one card: the title it is about, what can be done with it in the order it is listed, and what its head
 * says: the video [underWay] when one is, and the card's [still] when it showed one.
 */
public data class CardMenu(
    val title: WatchedTitle,
    val actions: List<CardAction>,
    val underWay: VideoUnderWay? = null,
    val still: String? = null,
)

/**
 * The video of a title the viewer is in the middle of: which one ([videoId], such as `tt0903747:2:3`), the episode's
 * name when the add-on gives one, and where they stopped in how long a video ([duration] is zero when not known).
 */
public data class VideoUnderWay(
    val videoId: String,
    val episodeName: String?,
    val position: Duration,
    val duration: Duration,
)

/** One thing the viewer can do with a card. Choosing it is either a [Go] (the screen navigates) or an [Edit]. */
public sealed interface CardAction {
    /** Leaves the screen: the host (a screen's route) opens the title or the stream list. */
    public sealed interface Go : CardAction

    /** Changes what Velvet remembers; `CardActions.perform` does it. */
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
