package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.TopDestination

/**
 * Where the user can go from the Library, supplied by the app: it knows which screens exist and owns the back stack.
 */
public class LibraryNavigation(
    /** Opens the page of a title; [cover] is the poster tapped, which the page shows until its own art. */
    public val onOpenTitle: (type: ContentType, titleId: String, cover: String?) -> Unit,
    /** Plays a title from a catalog (a movie, or a series' next episode). */
    public val onPlayTitle: (type: ContentType, titleId: String) -> Unit,
    /** Resumes the movie or episode the user was in: a card that says how much is left, or a menu's Resume. */
    public val onResume: (type: ContentType, videoId: String) -> Unit,
    /**
     * Plays the movie or episode the user was in from a poster, which doesn't say it resumes: the player asks, when
     * Settings say to, whether to resume or start over.
     */
    public val onPlayVideo: (type: ContentType, videoId: String) -> Unit,
    /** Goes to another page of the top navigation. */
    public val onSelectDestination: (TopDestination) -> Unit,
)
