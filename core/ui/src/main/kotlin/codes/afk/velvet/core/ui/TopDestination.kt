package codes.afk.velvet.core.ui

import codes.afk.velvet.core.designsystem.icon.RemixIcon

/**
 * The places the main navigation can lead: the TV's top bar shows them in this order (Search and Settings as icons),
 * the phone's tab bar shows Home, Search and Library (Settings opens from Home's top row). A screen passes only the
 * destinations that exist, so an unbuilt page is hidden from the bar instead of being a dead entry.
 */
public enum class TopDestination(public val label: String, public val icon: RemixIcon) {
    Search("Search", RemixIcon.Search),
    Home("Home", RemixIcon.Home),
    Movies("Movies", RemixIcon.Movies),
    Series("Series", RemixIcon.Series),
    Library("Library", RemixIcon.Library),
    Settings("Settings", RemixIcon.Settings),
}
