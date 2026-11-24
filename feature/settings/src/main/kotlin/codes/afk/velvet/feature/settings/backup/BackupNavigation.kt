package codes.afk.velvet.feature.settings.backup

/** Where the user can go from the Backup page, supplied by the app: it owns the back stack. */
public class BackupNavigation(
    /** Leaves the page. */
    public val onBack: () -> Unit,
    /** A backup was restored: the app goes home, with the add-ons it brought. */
    public val onRestored: () -> Unit,
)
