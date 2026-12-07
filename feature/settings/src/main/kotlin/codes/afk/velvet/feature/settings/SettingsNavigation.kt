package codes.afk.velvet.feature.settings

import codes.afk.velvet.core.ui.TopDestination

/** Where the user can go from Settings, supplied by the app: it owns the back stack and the setup flow. */
public class SettingsNavigation(
    /** Opens the screen where add-ons are added. */
    public val onAddAddon: () -> Unit,
    /** Goes to another page of the top navigation. */
    public val onSelectDestination: (TopDestination) -> Unit,
    /** Leaves Settings, where it was opened over another page (the phone's Back). */
    public val onBack: () -> Unit = {},
    /**
     * Opens the Add-ons page, or null where the add-ons are a pane of Settings itself (the TV): each add-on's row then
     * opens its choices there.
     */
    public val onOpenAddons: (() -> Unit)? = null,
    /** Opens the Backup page, or null where the app has none: no row offers it. */
    public val onOpenBackup: (() -> Unit)? = null,
    /** Opens the subtitle style page, or null while the app has none (the TV): there is no row for it then. */
    public val onOpenSubtitleStyle: (() -> Unit)? = null,
    /** Opens the Appearance page, or null where Appearance is a pane of Settings itself (the TV). */
    public val onOpenAppearance: (() -> Unit)? = null,
)

/** Where the viewer can go from the Appearance page, supplied by the app: it owns the back stack. */
public class AppearanceNavigation(public val onBack: () -> Unit)
