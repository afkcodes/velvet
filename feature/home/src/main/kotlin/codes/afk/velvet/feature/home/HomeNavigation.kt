package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.TopDestination

/** Where the user can go from Home, supplied by the app: it knows which screens exist and owns the back stack. */
public class HomeNavigation(
    /** Opens the page of a title, with the picture of what was tapped ([cover]) standing in until its art comes. */
    public val onOpenTitle: (type: ContentType, titleId: String, cover: String?) -> Unit,
    /** Plays a title from a catalog (a movie, or a series' next episode). */
    public val onPlayTitle: (type: ContentType, titleId: String) -> Unit,
    /** Resumes the movie or episode the user was in. */
    public val onResume: (type: ContentType, videoId: String) -> Unit,
    /** Opens the screen where add-ons are added. */
    public val onAddAddon: () -> Unit,
    /** Goes to another page of the top navigation (Search, Library, Settings): Home's own tabs stay in Home. */
    public val onSelectDestination: (TopDestination) -> Unit,
    /** Opens the full list of a catalog, or null while the app has no such screen. */
    public val onSeeAll: ((catalog: CatalogKey) -> Unit)? = null,
    /** Adds a title to the watchlist or takes it off, or null while the app has no watchlist: Home then shows no +. */
    public val onToggleWatchlist: ((type: ContentType, titleId: String) -> Unit)? = null,
)
