package codes.afk.velvet.core.ui

import codes.afk.velvet.core.designsystem.icon.VelvetGlyph

/**
 * The places the main navigation can lead: the TV's top bar shows them in this order (Search and Settings as icons),
 * the phone's tab bar shows Home, Search and Library (Settings opens from Home's top row). A screen passes only the
 * destinations that exist, so an unbuilt page is hidden from the bar instead of being a dead entry.
 */
public enum class TopDestination(public val label: String, public val icon: VelvetGlyph) {
    Search("Search", VelvetGlyph.Search),
    Home("Home", VelvetGlyph.Home),
    Movies("Movies", VelvetGlyph.Movies),
    Series("Series", VelvetGlyph.Series),
    Library("Library", VelvetGlyph.Library),
    Settings("Settings", VelvetGlyph.Settings),
}
