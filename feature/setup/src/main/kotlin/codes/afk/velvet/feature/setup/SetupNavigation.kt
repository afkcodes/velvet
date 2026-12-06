package codes.afk.velvet.feature.setup

/** Where Setup can lead, supplied by the app: it owns the back stack. */
public class SetupNavigation(
    /** The viewer is done adding add-ons: Home. */
    public val onContinue: () -> Unit,
    /**
     * Opens Settings, or null where Setup is not the first screen (it was opened to add one more add-on, and Back
     * returns): no Settings button is offered.
     */
    public val onOpenSettings: (() -> Unit)?,
    /**
     * Goes straight to restoring a backup, or null where Setup is not the first screen: no restore button is offered.
     */
    public val onRestore: (() -> Unit)?,
)
