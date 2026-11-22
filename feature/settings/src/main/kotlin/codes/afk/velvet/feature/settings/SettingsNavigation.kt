package codes.afk.velvet.feature.settings

import codes.afk.velvet.core.ui.TopDestination

/** Where the user can go from Settings, supplied by the app: it owns the back stack and the setup flow. */
public class SettingsNavigation(
    /** Opens the screen where add-ons are added. */
    public val onAddAddon: () -> Unit,
    /** Goes to another page of the top navigation. */
    public val onSelectDestination: (TopDestination) -> Unit,
)
