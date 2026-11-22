package codes.afk.velvet.core.ui

import codes.afk.velvet.core.designsystem.icon.PhosphorIcon

/**
 * The places the main navigation can lead: the TV's top bar shows them in this order (Search and Settings as icons),
 * the phone's bottom bar shows Home, Search, Library and Settings. A screen passes only the destinations that exist, so
 * an unbuilt page is hidden from the bar instead of being a dead entry.
 */
public enum class TopDestination(public val label: String, public val icon: PhosphorIcon) {
    Search("Search", PhosphorIcon.Search),
    Home("Home", PhosphorIcon.Home),
    Movies("Movies", PhosphorIcon.Movies),
    Series("Series", PhosphorIcon.Series),
    Library("Library", PhosphorIcon.Library),
    Settings("Settings", PhosphorIcon.Settings),
}
