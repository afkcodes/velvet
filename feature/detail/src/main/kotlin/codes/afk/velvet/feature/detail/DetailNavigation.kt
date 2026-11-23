package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.model.ContentType

/** Where the user can go from a title's page, supplied by the app: it owns the back stack. */
public class DetailNavigation(
    /**
     * Opens the player for [videoId] (a movie, or an episode of [title]): its release has already been handed over, so
     * nothing but the video's names rides in the key.
     */
    public val onOpenPlayer: (type: String, videoId: String, title: String) -> Unit,
    /** Opens the page of another title ("More Drama"). */
    public val onOpenTitle: (type: ContentType, id: String) -> Unit,
    /** Leaves the page. */
    public val onBack: () -> Unit,
)
