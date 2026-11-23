package codes.afk.velvet.core.navigation.stage

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavEntry
import codes.afk.velvet.core.designsystem.flight.CoverFlights
import codes.afk.velvet.core.designsystem.flight.FlightPage
import codes.afk.velvet.core.designsystem.motion.PageParts
import kotlinx.coroutines.Job

/**
 * One page on the stage: composed, and maybe on screen.
 *
 * **Everything that moves it is a value here, read in a draw phase.** There is no transition object and no clock of a
 * page's own: [arrival] is where it is between off to the right and in place, and interrupting a page is only a new
 * target for it.
 */
@Stable
internal class PageSlot(
    entry: NavEntry<Placed>,
    val place: Placed,
    flights: CoverFlights,
    arrival: Float = 1f,
    fade: Float = 1f,
    slideDp: Float = 0f,
    entering: Boolean = false,
) {
    val key: String = place.contentKey

    /** It arrives and leaves as a cross-fade, not from the side ([StageMetadata.crossFade]). */
    val crossFades: Boolean = entry.crossFades

    /** The tab bar stands over it as over a root ([StageMetadata.keepsTabBar]); a root always has it. */
    val carriesChrome: Boolean = place.depth == 0 || entry.keepsTabBar
    var entry: NavEntry<Placed> by mutableStateOf(entry)

    /** 0 off to the right of the screen, 1 in place. */
    val arrival = Animatable(arrival)

    /** Over what is under it, in a tab change: 0 not at all, 1 whole. */
    val fade = Animatable(fade)

    /** Where a tab's body stands either side of its place, in dp. */
    val slide = Animatable(slideDp)

    /** Its parts, which enter after a push. */
    val parts = PageParts(entering)

    /** The page as cover flights see it: its cards, its hero, and its arrival, which a flight to it lands with. */
    val flight = FlightPage(key, flights, arriving = { this.arrival.isRunning }, moves = { this.arrival.value })

    /** Off the stack, and going as soon as it has come to rest. */
    var leaving: Boolean by mutableStateOf(false)

    /** On a tab left by a tab change turned back: it goes under the page when it has faded. */
    var fadingOut: Boolean = false

    /** The page pushed over this one, whose arrival is how far this one has gone under. */
    var above: PageSlot? by mutableStateOf(null)

    /** The page the finger or the tab bar is on. Nothing else takes a touch or hears back. */
    var isTop: Boolean by mutableStateOf(false)

    /** Its arrival, waiting for its first frames to reach the screen. A pop or a finger takes that back. */
    var opening: Job? = null

    private val atRest by derivedStateOf { this.arrival.value >= 1f && !this.arrival.isRunning }

    /** Nothing shows through it. */
    val isOpaque: Boolean
        get() = atRest && fade.value >= 1f && !fade.isRunning

    val isMoving: Boolean
        get() = arrival.isRunning || fade.isRunning || slide.isRunning
}
