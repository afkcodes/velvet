package codes.afk.velvet.feature.home.seeall

import codes.afk.velvet.core.model.ContentType

/** Where the user can go from the see-all screen, supplied by the app: it owns the back stack. */
public class SeeAllNavigation(
    /** Opens the page of a title, whose poster showed [cover]. */
    public val onOpenTitle: (type: ContentType, titleId: String, cover: String?) -> Unit,
    /** Plays a title from a catalog (a movie, or a series' next episode). */
    public val onPlayTitle: (type: ContentType, titleId: String) -> Unit,
    /** Resumes the movie or episode the user was in. */
    public val onResume: (type: ContentType, videoId: String) -> Unit,
    public val onBack: () -> Unit,
)
