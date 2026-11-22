package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.ContentType

/**
 * Where the user can go from the Library, supplied by the app: it knows which screens exist and owns the back stack.
 */
public class LibraryNavigation(
    /** Opens the page of a title. */
    public val onOpenTitle: (type: ContentType, titleId: String) -> Unit,
    /** Resumes the movie or episode the user was in. */
    public val onResume: (type: ContentType, videoId: String) -> Unit,
)
