package codes.afk.velvet.core.designsystem.flight

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Density
import codes.afk.velvet.core.designsystem.motion.Poses
import kotlinx.coroutines.CoroutineScope

/**
 * What makes a card's picture and a page's hero one picture: the page the card opens. A title is its protocol type
 * (`movie`, `series`) and its id, the same on every card that opens it and on its page.
 */
@Immutable public data class FlightKey(val kind: String, val id: String)

/**
 * One page of a stage, as flights see it: where its cards were pressed ([key]), where covers land on it, and what moves
 * it. The stage makes one for each page and provides it to the page's content ([LocalFlightPage]).
 *
 * @param arriving whether the page is moving in or out: a flight to or from it lands when it rests.
 * @param moves reads what moves the page, so a bed on it draws again as the page moves.
 */
@Stable
public class FlightPage(
    public val key: String,
    internal val flights: CoverFlights,
    internal val arriving: () -> Boolean,
    internal val moves: () -> Unit,
) {
    internal val root = FlightRoot()

    /** The heroes on the page that covers land on. */
    internal val targets = HashMap<FlightKey, FlightEnd>()

    /** What flew in as the page opened: what flies back as it closes. */
    internal var flew: FlightKey? = null

    /**
     * A flyer is being drawn inside this page, outside its own bounds as it goes: the layer that moves the page must
     * not be a texture now. Read in a layer's block.
     */
    public val holdsFlyer: Boolean
        get() {
            val bed = flew?.let { targets[it] }?.bed ?: return false
            return flights.deck.flyingIn(bed)
        }
}

/** The page being composed, on a stage that flies covers; null off the stage (the TV, a preview, a test). */
public val LocalFlightPage: ProvidableCompositionLocal<FlightPage?> = staticCompositionLocalOf { null }

/** The stage every flight is measured over: put it on the box the pages stand in. */
public fun Modifier.flightStage(flights: CoverFlights): Modifier = onPlaced { flights.deck.placed(it) }

/** Where [page] stands at rest: put it after the layer that moves the page. */
public fun Modifier.flightRoot(page: FlightPage): Modifier = onPlaced { page.root.coordinates = it }

/**
 * A card's picture flying into the hero of the title page it opens, and back again on a pop (Uta's `CoverFlights`, ADR
 * 0016). All of it is drawn by the [FlightDeck]; this is which ends, and when. The stage calls [pushed], [popped],
 * [forgetTaken] and [landNow] as its pages change.
 *
 * ### Only the card that was pressed flies
 * The same title can be in two rows of a page, so a card is an end only once it has been pressed: pressing records
 * which card it was, by its place in the composition, against the page it is on. A pop flies back to that very card; a
 * card that has gone means no flight, never a picture flying from nowhere.
 *
 * ### A pop flies back only if both ends are in view
 * A row scrolled away, or a hero scrolled off the top of its page, just pops.
 */
@Stable
public class CoverFlights(scope: CoroutineScope) {
    internal val deck = FlightDeck(scope)

    /** The card pressed on each page, by the page's key. */
    internal val pressed = mutableStateMapOf<String, Long>()

    /** That card's end, while it is composed. */
    private val cards = HashMap<String, FlightEnd>()

    private var taken: Taken? = null

    /** The title whose page a card was just taken for: that page's hero is hidden, waiting for the flyer. */
    private var incoming: FlightKey? by mutableStateOf(null)

    /** Off under reduced motion: nothing flies. */
    public var enabled: Boolean
        get() = deck.enabled
        set(value) {
            deck.enabled = value
        }

    /** The density of the stage's composition. */
    public var density: Density
        get() = deck.density
        set(value) {
            deck.density = value
        }

    /** Something is in the air: the pages it flies between stay until it has come down. */
    public val flying: Boolean
        get() = deck.flying

    internal fun card(pageKey: String, identity: Long, end: FlightEnd) {
        if (pressed[pageKey] == identity) cards[pageKey] = end
    }

    internal fun take(pageKey: String, identity: Long, key: FlightKey, end: FlightEnd) {
        pressed[pageKey] = identity
        cards[pageKey] = end
        taken = Taken(key, end)
        incoming = key
    }

    /** Whether a card's picture is on its way to [key]'s hero, which waits for it hidden. Read in the draw phase. */
    internal fun awaits(key: FlightKey): Boolean = incoming == key

    /** Another tab: whatever was taken is not for a later page. */
    public fun forgetTaken() {
        taken = null
        incoming = null
    }

    /** Everything comes down where it stands: a finger has taken the page. */
    public fun landNow() {
        incoming = null
        deck.landNow()
    }

    /**
     * A page was pushed: the picture taken flies to it, once its hero is there (a few frames at the most). The hero,
     * hidden for it since the tap, is then the flight's to show; with no flight, it is shown.
     */
    public suspend fun pushed(to: FlightPage) {
        val going = taken ?: return
        taken = null
        try {
            repeat(FRAMES_TO_FIND_THE_HERO) {
                val hero = to.targets[going.key]
                if (hero != null && hero.isThere) {
                    to.flew = going.key
                    deck.fly(FlightPlan(from = going.card, to = hero, carriers = to.arriving))
                    return
                }
                withFrameNanos {}
            }
        } finally {
            incoming = null
        }
    }

    /** A page is closing: its picture flies back to the card it came from, if both are in view. */
    public fun popped(from: FlightPage, to: FlightPage) {
        val hero = from.flew?.let { from.targets[it] }?.takeIf(::inView) ?: return
        val card = cards[to.key]?.takeIf(::inView) ?: return
        deck.fly(FlightPlan(from = hero, to = card, carriers = from.arriving))
    }

    /** [end] is on its page and will stand on the stage, clear of its top and foot, when its page rests. */
    private fun inView(end: FlightEnd): Boolean = end.isThere && deck.standsInView(end, Poses.FlightInView)

    private class Taken(val key: FlightKey, val card: FlightEnd)

    private companion object {
        /** The hero is in the page's first frame; a page slower than this flies nothing. */
        const val FRAMES_TO_FIND_THE_HERO = 4
    }
}
