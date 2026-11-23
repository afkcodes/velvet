package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.TopDestination

/**
 * Where the user can go from the Library, supplied by the app: it knows which screens exist and owns the back stack.
 */
public class LibraryNavigation(
    /** Opens the page of a title. */
    public val onOpenTitle: (type: ContentType, titleId: String) -> Unit,
    /** Plays a title from a catalog (a movie, or a series' next episode). */
    public val onPlayTitle: (type: ContentType, titleId: String) -> Unit,
    /** Resumes the movie or episode the user was in. */
    public val onResume: (type: ContentType, videoId: String) -> Unit,
    /** Goes to another page of the top navigation. */
    public val onSelectDestination: (TopDestination) -> Unit,
)
