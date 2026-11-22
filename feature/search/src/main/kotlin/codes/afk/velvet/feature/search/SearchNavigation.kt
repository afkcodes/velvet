package codes.afk.velvet.feature.search

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.TopDestination

/** Where the user can go from Search, supplied by the app: it knows which screens exist and owns the back stack. */
public class SearchNavigation(
    /** Opens the page of a title. */
    public val onOpenTitle: (type: ContentType, titleId: String) -> Unit,
    /** Goes to another page of the top navigation. */
    public val onSelectDestination: (TopDestination) -> Unit,
)
