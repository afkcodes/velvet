package codes.afk.velvet.core.designsystem.perf

/**
 * A part of TV Home that the profile build can leave out, so that what each one costs a television's GPU can be
 * measured by drawing Home without it (tools/tv-home-bisect.md). Its [key] is how it is named there: `cardClip` for
 * [CardClip].
 *
 * Temporary, a measuring tool: this file and every read of [PerfSwitches] go once the cost is found.
 */
public enum class PerfSwitch {
    /** Home's backdrop pictures (`TvBackdrop`): the page colour shows in their place. */
    Backdrop,

    /** The shades over Home's backdrop (`TvBackdrop`'s `artShades`). */
    Shades,

    /** A card's rounded corners (Projector's `surface` clip): the card is clipped to its rectangle instead. */
    CardClip,

    /**
     * The dimming of every card but the focused one (Projector's `surface` colour filter). A colour filter on a
     * graphics layer has each dimmed card drawn through a buffer of its own.
     */
    CardDim,

    /** A card's picture (`TvCard`'s image): the card shows its flat colour. */
    CardArt,

    /** The light behind the focused card (Projector's halo). */
    Halo,

    /** The glint that sweeps across a card as it takes focus (Projector's glint). */
    Glint,

    /** The focused card's growth (Projector's scale): it stays its size. */
    FocusScale,

    /** The hero's words: its kicker, logo or name, facts and plot (`TvHero`). Its buttons stay. */
    HeroText,

    /** The fade of rows above the focused one (`TvRows`): they go and come back at once, never half drawn. */
    RowsFade;

    /** The switch's name in `debug.velvet.perf.off`. */
    public val key: String
        get() = name.replaceFirstChar(Char::lowercaseChar)
}

/**
 * Which [PerfSwitch]es are off. Every part is on unless the profile build switched it off as it started, before its
 * first frame; nothing in debug or release builds calls [switchOff], so there [isOn] is always true and every screen is
 * drawn as it would be without this.
 *
 * It is read while drawing, so it is a plain set of bits, written once on the main thread before anything is drawn.
 */
public object PerfSwitches {
    private var off = 0

    /** Whether [switch] is on: always, unless the profile build switched it off. */
    public fun isOn(switch: PerfSwitch): Boolean = (off and switch.bit) == 0

    /**
     * Switches off exactly the parts [names] lists, by [PerfSwitch.key], separated by commas ("shades,cardClip"; case
     * and spaces do not matter), and every other part on. Returns the names that match no switch, so a typo shows.
     */
    public fun switchOff(names: String): List<String> {
        val named = names.split(',').map(String::trim).filter(String::isNotEmpty).associateWith(::switchNamed)
        off = named.values.filterNotNull().fold(0) { bits, switch -> bits or switch.bit }
        return named.filterValues { it == null }.keys.toList()
    }

    private fun switchNamed(word: String): PerfSwitch? =
        PerfSwitch.entries.find { it.key.equals(word, ignoreCase = true) }

    private val PerfSwitch.bit: Int
        get() = 1 shl ordinal
}
