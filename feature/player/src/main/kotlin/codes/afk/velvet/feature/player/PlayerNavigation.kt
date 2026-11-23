package codes.afk.velvet.feature.player

/** Where the player can go, supplied by the app: it owns the back stack. */
public class PlayerNavigation(
    /** The viewer is done (the position is saved): leave the player. */
    public val onBack: () -> Unit,
    /**
     * The viewer wants another release, or the chosen one is gone (the process restarted): show the title's sources.
     */
    public val onChooseAnother: () -> Unit,
)
