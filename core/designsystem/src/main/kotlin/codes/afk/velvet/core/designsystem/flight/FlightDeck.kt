package codes.afk.velvet.core.designsystem.flight

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
 * ### What flies is the card's own drawing, turning into the hero's look
 * Uta's desktop rule (`motion.md` §2): the card's own drawing (its picture, its shade and its logo) is the one picture
 * certain to match where it left and where it returns. Toward a hero it is cropped as the hero crops it
 * ([FlightEnd.crop]) and, on its own progress, cross-fades into the hero's look ([FlightEnd.look]: the hero's art, its
 * blur and its shade, baked before it took off), so it comes down as exactly what the hero draws and goes in one frame,
 * with nothing on the page changing after (the owner saw the blur come late, as a flash). Going home it is the reverse:
 * it leaves as the hero's look and comes down as exactly the card. A look baked too late for the take-off grows in over
 * the rest of the way; one that comes only after the landing grows in where it rests, a second and a half at most; a
 * hero that gets none is shown under the flyer, which fades over it in [Arrives].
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

    /** A hero's look that came only once the flyer had landed, growing in where it rests. */
    private val lookAtRest = Animatable(0f)
    private val painter = FlyerPainter()
    private var job: Job? = null
    private var trip: Flight? by mutableStateOf(null)
    private var stage: LayoutCoordinates? = null

    /**
     * One more each frame a flyer is in the air: the bed reads it, so a scroll under a flyer at rest draws it again.
     */
    private var follows: Long by mutableLongStateOf(0L)

    /**
     * A hero hidden as a flight to it was asked for, until that flight takes off and hides its ends itself. Another in
     * its place, or none, shows it again: the flight it waited for is not coming, or now hides it.
     */
    private var waitingHero: FlightEnd? = null
        set(value) {
            if (value === field) return
            field?.hidden = false
            value?.hidden = true
            field = value
        }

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

    /**
     * Sends [plan] on its way, from wherever anything stands now. What is not there flies nothing. It takes off once
     * the card's drawing is recorded, and once the hero's look is baked, or a frame later without it.
     */
    fun fly(plan: FlightPlan) {
        val ready = enabled && stage != null
        if (!ready || !plan.bothThere) return
        val picture = plan.picture
        picture.record()
        // A hero waits, hidden, for the flyer that brings its look: it is never seen on its page before it lands.
        waitingHero = plan.to.takeIf { it !== picture && !it.keepsPlace && (!it.hidden || it === waitingHero) }
        trip?.superseded = true
        job?.cancel()
        job =
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                var frames = 0
                while (!picture.recorded && frames < MAX_FRAMES_TO_RECORD) {
                    withFrameNanos {}
                    frames++
                }
                if (plan.awaitsLook) withFrameNanos {}
                takeOff(plan, picture)
            }
    }

    private suspend fun takeOff(plan: FlightPlan, picture: FlightEnd) {
        val before = trip
        // Shown again, and hidden with the flight's ends below in the same step: no frame comes between.
        waitingHero = null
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
                val following = launch { follow(flight, tick = { follows++ }, gone = ::landNow) }
                coroutineScope {
                    launch { rect.animateTo(flight.rest, Feels.Ghost.spec(FLYER_REST), rect.velocity) }
                    val rest = with(flight) { density.restCorner() }
                    launch { corner.animateTo(rest, Feels.Ghost.spec(CORNER_REST), corner.velocity) }
                }
                snapshotFlow(plan.carriers).first { !it }
                // One frame drawn where it rests, as the end it lands on: the frame before it goes is that end,
                // exactly.
                withFrameNanos {}
                if (flight.handsOver) landOnHero(flight)
                following.cancel()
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
        lookAtRest.snapTo(0f)
        if (flight.fromGround) {
            rect.snapTo(flight.start)
            corner.snapTo(with(flight) { density.startCorner() })
        }
        flight.started = true
    }

    /**
     * It has come down on a hero. Having become the hero's look on the way, it is the hero, pixel for pixel, and goes
     * in one frame as it lands ([land]). A look that came too late for the way grows in where it rests, waited for a
     * second and a half at most, as Home's hero waits for its title's detail; with none, the hero is shown under it and
     * it fades over it.
     */
    private suspend fun landOnHero(flight: Flight) {
        if (flight.becameLook) return
        val hero = flight.plan.to
        if (hero.look() == null) withTimeoutOrNull(MOST_WAIT_MS) { snapshotFlow { hero.look() }.first { it != null } }
        if (hero.look() != null) {
            lookAtRest.animateTo(1f, Arrives.fade())
            withFrameNanos {}
        } else {
            flight.showEnds()
            flight.handingOver = true
            handOver.animateTo(0f, Arrives.fade())
        }
    }

    /** Everything is back where it stands, now, with nothing in the air: a finger has taken the page. */
    fun landNow() {
        trip?.superseded = true
        job?.cancel()
        waitingHero = null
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
        // A scroll under the end it lands on moves nothing else: read each frame's count to be drawn with it.
        follows
        val drift = now.drift(stage) ?: Offset.Zero
        val origin = here.localPositionOf(stage, Offset.Zero)
        // The flyer keeps its own spring in the frame of what it lands on: all it draws moves with that end.
        translate(origin.x + drift.x, origin.y + drift.y) {
            val page = bed.page?.root?.coordinates?.takeIf { now.clipped && it.isAttached }
            if (page == null) {
                with(painter) {
                    drawFlyer(now, rect.value, corner.value, lookAtRest.value, bed.layers)
                }
            } else {
                // Over the page of the bed only: an end that keeps its place stands under its own page's words.
                val at = stage.localPositionOf(page, Offset.Zero) - drift
                clipRect(at.x, at.y, at.x + page.size.width, at.y + page.size.height) {
                    with(painter) {
                        drawFlyer(now, rect.value, corner.value, lookAtRest.value, bed.layers)
                    }
                }
            }
        }
    }

    private companion object {
        val FLYER_REST = Rect(Poses.FLYER_REST_PX, Poses.FLYER_REST_PX, Poses.FLYER_REST_PX, Poses.FLYER_REST_PX)
        const val CORNER_REST = .25f

        /** A picture that has not drawn in this many frames is not coming: nothing flies. */
        const val MAX_FRAMES_TO_RECORD = 3
    }
}

/** As long as a landing waits for its hero's look, as Home's hero waits for its title's detail. */
private const val MOST_WAIT_MS = 1_500L

/**
 * While [flight] is in the air, each frame: [tick]s, so the flyer is drawn again, since a scroll or a layout shift
 * under the end it lands on moves where it lands without anything else changing; and calls [gone], once, if that end is
 * no longer there (a lazy list disposed the card): there is no place left to fly to.
 */
private suspend fun follow(flight: Flight, tick: () -> Unit, gone: () -> Unit) {
    while (true) {
        withFrameNanos {}
        if (!flight.plan.to.isThere) return gone()
        tick()
    }
}
