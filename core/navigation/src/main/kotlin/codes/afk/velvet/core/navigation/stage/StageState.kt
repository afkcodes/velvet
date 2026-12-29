package codes.afk.velvet.core.navigation.stage

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.unit.Density
import androidx.navigation3.runtime.NavEntry
import codes.afk.velvet.core.designsystem.flight.CoverFlights
import codes.afk.velvet.core.designsystem.motion.Feel
import codes.afk.velvet.core.designsystem.motion.Poses
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The pages, what is on screen, and how one gives way to another: Uta's page stage (ADR 0016), one value a page instead
 * of a timeline. The transitions are in `StageTransitions.kt`, the back gesture in `BackGesture.kt`, and putting away
 * what has come to rest in `StageTidy.kt`.
 *
 * ### Why this and not `NavDisplay`
 *
 * `NavDisplay` runs one `AnimatedContent`: two pages at a time on one transition's clock. Uta's page follows a finger
 * 1:1, carries its speed into a spring and goes back from anywhere; on a transition a gesture seeks by a fraction of
 * the spring's duration, so a page cannot follow a finger, and the page under is composed anew at every pop, which Uta
 * measured as its largest hitch (41 to 48 ms). Here [PageSlot.arrival] is the whole of it. The entries and their state
 * are still Navigation 3's own decorators'.
 *
 * ### What stays composed, and why it is bounded
 *
 * The page on top, the one under it, and the top page of each tab that has been shown: so back and a tab change have
 * nothing to compose. One of those not in view is composed and not placed, so it draws nothing, takes no touch, hears
 * no back and is not read by a screen reader; its lifecycle is held at created, so nothing it collects recomposes it (a
 * page not placed still asks the window for a frame when it changes). Anything else on a stack is its saved state only.
 *
 * ### Covers fly between its pages
 * A card's picture flies into the hero of the title page it opens and back on a pop ([CoverFlights], drawn on the page
 * in the hero's bed); a page stays until what is in the air has come down.
 */
@Stable
public class StageState internal constructor(private val scope: CoroutineScope) {
    /** In composition order, which never changes for a page, so nothing moves between frames. */
    internal var composed: List<PageSlot> by mutableStateOf(emptyList())

    /** Bottom first. Read in placement and in derived values. */
    internal var stack: List<PageSlot> by mutableStateOf(emptyList())

    /** The page on top. Plain: it changes only as [show] runs, in the composition that shows it. */
    internal var top: PageSlot? = null
        private set

    internal var reduced: Boolean = false
    internal var density: Density = Density(1f)

    /** The covers flying between its pages: the card tapped and the hero of the page it opened. */
    internal val flights = CoverFlights(scope)

    /** The width of the stage in pixels. Written as it is measured. */
    internal var widthPx: Float = 0f

    internal var entries: StageEntries? by mutableStateOf(null)
        private set

    /** What [show] decided, run by [start] once the composition holding it has been applied. */
    internal var starting: (() -> Unit)? = null
    internal var handed: Handed? = null
    internal var gesture: BackGesture? by mutableStateOf(null)

    /** The lowest page on screen: everything under an opaque page is not. Read in placement. */
    internal val lowestShown: Int by derivedStateOf {
        val pages = stack
        var i = pages.lastIndex
        while (i > 0 && !pages[i].isOpaque) i--
        i
    }

    /** Where [slot] is, bottom first. */
    internal fun zOf(slot: PageSlot): Int = stack.indexOf(slot)

    /** Whether [slot] is on screen: on the stack, and not under an opaque page. What is placed, by the same rule. */
    internal fun shows(slot: PageSlot): Boolean = zOf(slot).let { it >= 0 && it >= lowestShown }

    /**
     * Nothing moves, nothing is in the air and no finger is on it: what is not wanted can go, and what is can be made.
     * A flight counts: what flies is the card's own drawing, so a page put away while it flew would take the card with
     * it.
     */
    internal val settled: Boolean by derivedStateOf {
        gesture == null && composed.none { it.isMoving } && !flights.flying
    }

    /** Whether back is the stage's: a page under the top one, or a finger already on it. */
    internal val backEnabled: Boolean
        get() = gesture != null || (entries?.visible?.size ?: 0) > 1

    /** What is on the stack now. Called in composition; what it reads is not what the composition depends on. */
    internal fun show(next: StageEntries) = Snapshot.withoutReadObservation { showNow(next) }

    private fun showNow(next: StageEntries) {
        entries = next
        refresh(next)
        val wanted = next.visible.last()
        val from = top
        when {
            from?.key == wanted.place.contentKey -> Unit
            from == null ->
                becomeTop(slotOf(wanted) ?: made(PageSlot(wanted, wanted.place, flights))).also { stack = listOf(it) }
            else -> change(from, wanted, next)
        }
    }

    private fun change(from: PageSlot, wanted: NavEntry<Placed>, next: StageEntries) {
        val kept = slotOf(wanted)
        val fresh = kept == null
        val change = changeFrom(from.place, wanted.place)
        val dir = tabDirection(from.place.root, wanted.place.root, next.roots)
        val to = kept ?: made(newSlot(change, wanted, dir))
        when (change) {
            PageChange.Push -> if (to.crossFades) crossIn(from, to) else push(from, to, fresh)
            PageChange.Pop -> if (from.crossFades) crossOut(from, to) else pop(from, to)
            PageChange.Tab -> tab(from, to, dir, fresh)
        }
    }

    private fun made(slot: PageSlot): PageSlot = slot.also { composed = composed + it }

    /** Runs what [show] decided. Called once the composition holding it has been applied. */
    internal fun start() {
        val run = starting ?: return
        starting = null
        run()
    }

    private fun slotOf(entry: NavEntry<Placed>): PageSlot? = composed.firstOrNull { it.key == entry.place.contentKey }

    private fun refresh(next: StageEntries) {
        composed.forEach { slot ->
            val latest =
                next.visible.firstOrNull { it.place.contentKey == slot.key }
                    ?: next.tops.firstOrNull { it.place.contentKey == slot.key }
            if (latest != null && latest !== slot.entry) slot.entry = latest
        }
    }

    /** [to] is the page the finger and the tab bar are on. */
    internal fun becomeTop(to: PageSlot): PageSlot {
        top?.isTop = false
        to.isTop = true
        top = to
        return to
    }

    /**
     * Started in the step that asked: a page must be at its first pose in the frame it is first drawn, and the first
     * thing a spring does is suspend for a frame anyway.
     */
    internal fun launchNow(block: suspend () -> Unit): Job =
        scope.launch(start = CoroutineStart.UNDISPATCHED) { block() }

    /** A spring and a velocity a let-go finger hands the next pop. */
    internal class Handed(val feel: Feel, val velocity: Float)
}

/** A page about to be pushed: off to the right, its parts held for their entrance. Under reduced motion, in place. */
private fun StageState.arriving(entry: NavEntry<Placed>): PageSlot =
    PageSlot(entry, entry.place, flights, arrival = if (reduced) 1f else 0f, entering = !reduced)

/** A tab's page about to come in: clear, and 16 dp to the side it comes from. Under reduced motion, whole. */
private fun StageState.fadingIn(entry: NavEntry<Placed>, dir: Int): PageSlot =
    PageSlot(
        entry,
        entry.place,
        flights,
        fade = if (reduced) 1f else 0f,
        slideDp = if (reduced) 0f else dir * Poses.TabX.value,
    )

/** A page not yet on the stage, in the pose [change] starts it from. */
private fun StageState.newSlot(change: PageChange, entry: NavEntry<Placed>, dir: Int): PageSlot =
    when (change) {
        PageChange.Push ->
            if (entry.crossFades) PageSlot(entry, entry.place, flights, fade = if (reduced) 1f else 0f)
            else arriving(entry)
        PageChange.Pop -> PageSlot(entry, entry.place, flights)
        PageChange.Tab -> fadingIn(entry, dir)
    }
