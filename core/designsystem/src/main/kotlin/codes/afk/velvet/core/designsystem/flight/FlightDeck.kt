package codes.afk.velvet.core.designsystem.flight

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.Poses
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Every cover flight, one at a time (Uta's `FlightDeck`, for covers).
 *
 * ### Why this and not `SharedTransitionLayout`
 * A flight has to start from wherever anything stands, on its own spring, be caught and turned round at any frame, and
 * the page it lands on must not recompose or lay out for it. A shared transition is tied to one `Transition`'s clock,
 * its lookahead pass cost Uta 10 to 20 ms in a pop's first frame, and what it flies is laid out again at each bound.
 * Here one [Animatable] holds a rectangle, and one node draws one render node under one transform, per frame, with no
 * layout and no composition.
 *
 * ### What flies is the card's own picture, both ways
 * Uta's desktop rule (`motion.md` §2): a title page's hero shows the title's backdrop once it has come, which is not
 * the poster that was tapped, so the card's own drawing is the one picture certain to match where it left and where it
 * returns. Where it lands on a hero it is cropped as the hero crops it ([FlightEnd.crop]), and it lets go of the hero
 * by fading over it in [Arrives]: the hero's art, its blur and its shade come in as it lands, not before.
 *
 * ### Interrupted, it goes on from where it stands
 * [fly] called mid-flight keeps the rectangle where it is and takes a new target; what the old flight hid is shown in
 * the same step.
 *
 * @param scope owns the flights: it must outlive any page.
 */
@Stable
internal class FlightDeck(private val scope: CoroutineScope) {
    private val rect = Animatable(Rect.Zero, Rect.VectorConverter, FLYER_REST)
    private val corner = Animatable(0f)
    private val handOver = Animatable(1f)
    private val painter = FlyerPainter()
    private var job: Job? = null
    private var trip: Flight? by mutableStateOf(null)
    private var stage: LayoutCoordinates? = null

    /** The composition's density: a draw scope's is good only while it draws. */
    var density: Density = Density(1f)

    /** Off under reduced motion: nothing flies. */
    var enabled: Boolean = true

    /** Is anything in the air, or handing over? Read it in a draw phase or a derived value. */
    val flying: Boolean
        get() = trip != null

    /** The stage everything flies over: where every rectangle is measured from. */
    fun placed(coordinates: LayoutCoordinates) {
        stage = coordinates
    }

    /** Is a flyer being drawn in [bed]? Read it in a draw phase or a layer's block. */
    fun flyingIn(bed: FlightBed): Boolean = trip?.bed === bed

    /** Whether [end] will stand on the stage when what moves it has come to rest, [margin] in from the top and foot. */
    fun standsInView(end: FlightEnd, margin: Dp): Boolean {
        val stage = stage
        val rest = stage?.let(end::restRect)
        return stage != null &&
            rest != null &&
            inPage(rest, stage.size.width.toFloat(), stage.size.height.toFloat(), with(density) { margin.toPx() })
    }

    /** Sends [plan] on its way, from wherever anything stands now. What is not there flies nothing. */
    fun fly(plan: FlightPlan) {
        val ready = enabled && stage != null
        if (!ready || !plan.bothThere) return
        val picture = plan.picture
        picture.record()
        trip?.superseded = true
        job?.cancel()
        job =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var frames = 0
                while (!picture.recorded && frames < MAX_FRAMES_TO_RECORD) {
                    withFrameNanos {}
                    frames++
                }
                takeOff(plan, picture)
            }
    }

    private suspend fun takeOff(plan: FlightPlan, picture: FlightEnd) {
        val before = trip
        // The same picture turned round in the air goes on from where it is seen; any other takes off from its card.
        val inAir = rect.value.takeIf { before?.started == true && before.picture === picture }
        val flight = stage?.let { planFlight(plan, picture, it, inAir) }
        land(before, keep = picture.takeIf { flight != null })
        trip = flight
        if (flight == null) {
            picture.stopRecording()
            return
        }
        flight.hideEnds()
        try {
            startFrom(flight)
            coroutineScope {
                launch { rect.animateTo(flight.rest, Feels.Ghost.spec(FLYER_REST), rect.velocity) }
                val rest = with(flight) { density.restCorner() }
                launch { corner.animateTo(rest, Feels.Ghost.spec(CORNER_REST), corner.velocity) }
            }
            snapshotFlow(plan.carriers).first { !it }
            if (flight.handsOver) {
                awaitReady(flight.plan.to)
                handOver(flight)
            }
        } finally {
            if (!flight.superseded) {
                land(flight, keep = null)
                if (trip === flight) trip = null
            }
        }
    }

    /** Its first pose, unless it goes on from one already in the air, which keeps its own. Then it is drawn. */
    private suspend fun startFrom(flight: Flight) {
        handOver.snapTo(1f)
        if (flight.fromGround) {
            rect.snapTo(flight.start)
            corner.snapTo(with(flight) { density.startCorner() })
        }
        flight.started = true
    }

    /**
     * A hero not yet ready to be shown (its picture still coming, its words not yet laid out) is waited for, a second
     * and a half at most, and given its own fade in under the flyer before the flyer lets go of it.
     */
    private suspend fun awaitReady(hero: FlightEnd) {
        if (hero.ready()) return
        withTimeoutOrNull(MOST_WAIT_MS) { snapshotFlow { hero.ready() }.first { it } }
        delay(Arrives.MS.toLong())
    }

    /** It has landed on a hero: the hero is shown under it, and it fades. */
    private suspend fun handOver(flight: Flight) {
        flight.showEnds()
        flight.handingOver = true
        handOver.animateTo(0f, Arrives.fade())
    }

    /** Everything is back where it stands, now, with nothing in the air: a finger has taken the page. */
    fun landNow() {
        trip?.superseded = true
        job?.cancel()
        land(trip, keep = null)
        trip = null
    }

    /** [flight]'s ends are shown again, and its picture stops recording unless the next flight [keep]s it. */
    private fun land(flight: Flight?, keep: FlightEnd?) {
        flight ?: return
        flight.showEnds()
        if (flight.picture !== keep) flight.picture.stopRecording()
    }

    /** How much of [bed] shows: all of it, but for a flyer handing over to the hero under it. Read in a layer block. */
    fun bedAlpha(bed: FlightBed): Float {
        val now = trip
        return if (now != null && now.bed === bed && now.handingOver) handOver.value else 1f
    }

    /**
     * [bed]'s one draw: the flyer of a flight drawn in it, in the bed's own place, in the stage's coordinates. Read in
     * the draw phase.
     */
    fun DrawScope.drawBed(bed: FlightBed) {
        val now = trip?.takeIf { it.bed === bed && it.started }
        val stage = stage
        val here = bed.coordinates?.takeIf { it.isAttached }
        if (now == null || stage == null || here == null) return
        // Where the stage's origin is as the page stands this frame: read what moves it, so this draws again with it.
        bed.page?.moves?.invoke()
        val origin = here.localPositionOf(stage, Offset.Zero)
        translate(origin.x, origin.y) {
            val page = bed.page?.root?.coordinates?.takeIf { now.clipped && it.isAttached }
            if (page == null) {
                with(painter) { drawFlyer(now, rect.value, corner.value) }
            } else {
                // Over the page of the bed only: an end that keeps its place stands under its own page's words.
                val at = stage.localPositionOf(page, Offset.Zero)
                clipRect(at.x, at.y, at.x + page.size.width, at.y + page.size.height) {
                    with(painter) { drawFlyer(now, rect.value, corner.value) }
                }
            }
        }
    }

    private companion object {
        val FLYER_REST = Rect(Poses.FLYER_REST_PX, Poses.FLYER_REST_PX, Poses.FLYER_REST_PX, Poses.FLYER_REST_PX)
        const val CORNER_REST = .25f

        /** As long as a landing waits for its hero, as Home's hero waits for its title's detail. */
        const val MOST_WAIT_MS = 1_500L

        /** A picture that has not drawn in this many frames is not coming: nothing flies. */
        const val MAX_FRAMES_TO_RECORD = 3
    }
}
