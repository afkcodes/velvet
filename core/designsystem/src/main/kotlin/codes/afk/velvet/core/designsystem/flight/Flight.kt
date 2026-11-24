package codes.afk.velvet.core.designsystem.flight

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import codes.afk.velvet.core.designsystem.focus.SoftShadow

/**
 * What flies, from where to where: a card's picture to a title page's hero, or back. Both ends are hidden while it
 * flies, unless one keeps its place.
 *
 * @param carriers what else is moving in this transition (the page): it lands when they rest, so a picture that gets
 *   there first does not hand over to a page still a dp away.
 */
internal class FlightPlan(val from: FlightEnd, val to: FlightEnd, val carriers: () -> Boolean = { false }) {
    /** Both ends are on their pages, placed. */
    val bothThere: Boolean
        get() = from.isThere && to.isThere

    /** The end whose drawing flies: the card's. A hero only shows the picture it is given. */
    val picture: FlightEnd
        get() = if (from.flies) from else to

    /** It flies to a hero whose look is not baked yet. */
    val awaitsLook: Boolean
        get() = to !== picture && to.look() == null
}

/**
 * One flight in the air: its plan, the picture that flies (a card's own drawing), the picture's rectangle where it took
 * off and where it comes to rest, and what each end shows of it.
 */
internal class Flight(
    val plan: FlightPlan,
    val picture: FlightEnd,
    val pictureInLayer: Rect,
    val start: Rect,
    val rest: Rect,
    /** Where the end it lands on stood at rest when this took off: what it has moved since is followed ([drift]). */
    val landingBox: Rect,
    val fromWindow: Rect,
    val toWindow: Rect,
    val fromGround: Boolean,
) {
    /** Where it is drawn: the bed of whichever end has one, the page's hero. */
    val bed: FlightBed? = plan.to.bed ?: plan.from.bed

    /** An end keeps its place (Home's hero): the flyer is seen only over the page of its bed. */
    val clipped: Boolean = plan.from.keepsPlace || plan.to.keepsPlace

    /** It lands on a hero, whose picture is not its own: it has to have become the hero's look by then. */
    val handsOver: Boolean = plan.to !== picture

    /** The end that is not the card: the hero whose look it turns into, or turns from on the way home. */
    val hero: FlightEnd = if (picture === plan.from) plan.to else plan.from

    /** What of the picture the hero shows, in shares of it: where the hero's look is drawn on the flyer. */
    val heroWindow: Rect = if (hero === plan.to) toWindow else fromWindow

    /** How far along it was when the hero's look was first there to draw; below 0 until then. Written as it draws. */
    var lookFrom: Float = -1f

    /** How much of the hero's look it shows at [p] of the way ([lookShare]). */
    fun lookShare(p: Float): Float = lookShare(p, lookFrom, toHero = hero === plan.to)

    /** It has come down as the hero's look, whole: what it lands on is what it shows. */
    val becameLook: Boolean
        get() = handsOver && lookFrom >= 0f && lookFrom < 1f

    /** The flyer's own scale: its larger picture's width. Its shadow is that size's. */
    val largerWidth: Float = maxOf(start.width, rest.width)

    /** The ends' shadows, each at its own end's size within the flyer's scale. */
    val leavingShadow: SoftShadow? = plan.from.shadow?.painter(largerWidth / start.width.coerceAtLeast(1f))
    val landingShadow: SoftShadow? = plan.to.shadow?.painter(largerWidth / rest.width.coerceAtLeast(1f))

    /** Its first pose has been written: nothing of it is drawn before that. */
    var started: Boolean = false

    /** A later flight has taken this one's place, and lands what this had hidden. */
    var superseded: Boolean = false

    /** It has landed and is fading over the hero it landed on. */
    var handingOver: Boolean = false

    /**
     * How far the end it lands on has moved since take-off, in the stage's coordinates: a scroll, a fling, a row above
     * it changing height. The flyer is drawn this far along, so it comes down exactly where that end is. Null if the
     * end is no longer there. Read in the draw phase.
     */
    fun drift(stage: LayoutCoordinates): Offset? =
        plan.to.restRect(stage)?.let { Offset(it.left - landingBox.left, it.top - landingBox.top) }

    /** Its ends are hidden while it flies, but for one that keeps its place. */
    fun hideEnds() {
        if (!plan.from.keepsPlace) plan.from.hidden = true
        if (!plan.to.keepsPlace) plan.to.hidden = true
    }

    /** Its ends are shown again. */
    fun showEnds() {
        plan.from.hidden = false
        plan.to.hidden = false
    }

    /** The corner it leaves with, in pixels: the card's, on what shows of it. */
    fun Density.startCorner(): Float = cornerOf(plan.from.radius.toPx(), shorterSide(fromWindow, start))

    /** The corner it comes to rest with, in pixels: the hero's, none. */
    fun Density.restCorner(): Float = cornerOf(plan.to.radius.toPx(), shorterSide(toWindow, rest))

    private fun shorterSide(window: Rect, picture: Rect): Float =
        minOf(window.width * picture.width, window.height * picture.height)
}

/**
 * The flight [plan] makes from where everything stands on [stage] now, with [picture]'s drawing; from [inAir] if it
 * goes on from a flyer already there. Null if an end or the picture is not there: what is not there flies nothing.
 */
internal fun planFlight(plan: FlightPlan, picture: FlightEnd, stage: LayoutCoordinates, inAir: Rect?): Flight? {
    val layer = picture.layer?.takeIf { picture.recorded && it.size.width > 0 && it.size.height > 0 }
    val fromBox = plan.from.liveRect(stage)
    val toBox = plan.to.restRect(stage)
    if (layer == null || fromBox == null || toBox == null) return null
    val drawn = Rect(0f, 0f, layer.size.width.toFloat(), layer.size.height.toFloat())
    // The picture's own shape: a card that crops a backdrop recorded all of it, wider than the card.
    val aspect = picture.pictureAspect().takeIf { it > 0f } ?: (drawn.width / drawn.height)
    val fromPicture = plan.from.pictureIn(fromBox, aspect)
    val toPicture = plan.to.pictureIn(toBox, aspect)
    return Flight(
        plan = plan,
        picture = picture,
        pictureInLayer = picture.pictureIn(drawn, aspect),
        start = inAir ?: fromPicture,
        rest = toPicture,
        landingBox = toBox,
        fromWindow = windowOf(fromBox, fromPicture),
        toWindow = windowOf(toBox, toPicture),
        fromGround = inAir == null,
    )
}
