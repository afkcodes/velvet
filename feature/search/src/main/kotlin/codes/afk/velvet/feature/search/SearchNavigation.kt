package codes.afk.velvet.feature.search

import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.TopDestination

/** Where the user can go from Search, supplied by the app: it knows which screens exist and owns the back stack. */
public class SearchNavigation(
    /** Opens the page of a title; [cover] is the poster tapped, which the page shows until its own art. */
    public val onOpenTitle: (type: ContentType, titleId: String, cover: String?) -> Unit,
    /** Plays a title from a catalog (a movie, or a series' next episode). */
    public val onPlayTitle: (type: ContentType, titleId: String) -> Unit,
    /** Resumes the movie or episode the user was in. */
    public val onResume: (type: ContentType, videoId: String) -> Unit,
    /** Goes to another page of the top navigation. */
    public val onSelectDestination: (TopDestination) -> Unit,
    /**
     * Opens [catalog] on [genre] (See all), from a tile of Browse; null where the app has no See all (TV, whose Search
     * shows no Browse yet).
     */
    public val onBrowse: ((catalog: CatalogKey, genre: String) -> Unit)? = null,
)
