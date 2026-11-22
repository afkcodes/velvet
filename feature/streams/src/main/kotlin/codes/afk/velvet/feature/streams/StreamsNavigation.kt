package codes.afk.velvet.feature.streams

/** Where the user can go from the stream list, supplied by the app: it owns the back stack. */
public class StreamsNavigation(
    /** The user chose a release (already handed over to the player); open the player. */
    public val onPlay: () -> Unit,
    /** Leave the list. */
    public val onBack: () -> Unit,
)
