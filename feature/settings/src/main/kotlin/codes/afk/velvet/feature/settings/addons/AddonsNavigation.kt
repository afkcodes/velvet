package codes.afk.velvet.feature.settings.addons

/** Where the viewer can go from the Add-ons page, supplied by the app: it owns the back stack and the setup flow. */
public class AddonsNavigation(
    /** Leaves the page, back to Settings. */
    public val onBack: () -> Unit,
    /** Opens an add-on's own page by its key (a hash, never its link). */
    public val onOpenAddon: (key: String) -> Unit,
    /** Opens the screen where add-ons are added, as the first one was. */
    public val onAddAddon: () -> Unit,
)
