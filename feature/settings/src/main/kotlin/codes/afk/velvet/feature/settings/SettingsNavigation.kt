package codes.afk.velvet.feature.settings

/** Where the user can go from Settings, supplied by the app: it owns the back stack and the setup flow. */
public class SettingsNavigation(
    /** Opens the screen where add-ons are added. */
    public val onAddAddon: () -> Unit
)
