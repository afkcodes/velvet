package codes.afk.velvet.core.designsystem.flight

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.motion.CoverShadow

/**
 * Where a page stands at rest: inside the layer that moves it, so its coordinates are the same whatever that layer is
 * doing. Each page of the stage has one ([flightRoot]).
 */
@Stable
internal class FlightRoot {
    var coordinates: LayoutCoordinates? = null
}

/**
 * One end of a cover flight: a card's picture, or a title page's hero, where it stands on its page (Uta's `FlightEnd`).
 *
 * It knows where it is, it can be hidden, and it can record what it draws, so what flies is **the card's own drawing**,
 * its render node moved: nothing to decode or load, and on landing the very same pixels go back where they were. It
 * costs a node and nothing else until it is asked to fly.
 *
 * @param radius the corner of the picture where it stands; the flyer's travels from one end's to the other's.
 * @param shadow the shadow it has where it stands, hidden with it while it flies: the flyer carries it, so it neither
 *   goes as the flight leaves nor comes as it lands.
 * @param crop how it shows its picture, cropped to fill it with this alignment as its `Image` does (a tile of a
 *   backdrop, a hero); null for a picture that is its box.
 * @param bed where a flyer is drawn when things stand over this end: see [FlightBed].
 * @param keepsPlace it is the ground of its page, with words and buttons on it (Home's hero): it is never hidden, and
 *   its flyer is seen only over the page it flies to or from, under that page's words.
 * @param flies its own drawing is what flies, both ways (a card's, with all that is drawn in its box): draw the picture
 *   uncut inside the clip that rounds it, so the flyer can open from what shows of it to what the other end shows.
 * @param pictureAspect the picture's own width over height, for an end that crops it ([crop]), read as it takes off; 0
 *   while it is not known, and the end's drawing is taken as the whole picture.
 * @param look a hero's look, the very picture it draws in its place (its art, the art's blur and its shade, baked),
 *   null until it is made: a flyer turns into it as it comes, and turns from it as it leaves, so where it lands or
 *   takes off it is the hero, pixel for pixel. Read in the draw phase.
 * @param awaited a card's picture is on its way to it: it draws nothing until the flyer that brings it has come down.
 */
@Stable
internal class FlightEnd(
    val radius: Dp,
    val shadow: CoverShadow? = null,
    val crop: BiasAlignment? = null,
    val bed: FlightBed? = null,
    val keepsPlace: Boolean = false,
    val flies: Boolean = false,
    val pictureAspect: () -> Float = { 0f },
    val look: () -> ImageBitmap? = { null },
    val awaited: () -> Boolean = { false },
) {
    var coordinates: LayoutCoordinates? = null
    var root: FlightRoot? = null

    /** Something flies in its place: it draws nothing where it stands. */
    var hidden: Boolean by mutableStateOf(false)

    /** It is the flyer: what it draws is recorded. */
    var recording: Boolean by mutableStateOf(false)
        private set

    var layer: GraphicsLayer? = null

    /**
     * What stands on its picture in its box (a card's foot shade, its logo or name), recorded beside [layer] at the
     * same size: the flyer lets it go sooner than the picture ([overlayShare]). Null for an end with none.
     */
    var overlay: GraphicsLayer? = null

    /** What [layer] holds is what it draws now: set as it records, cleared as a flight asks it to. */
    var recorded: Boolean = false

    /** On a page, and placed. */
    val isThere: Boolean
        get() = coordinates?.isAttached == true

    /** It is asked to record for a flight. */
    fun record() {
        if (!recording) recorded = false
        recording = true
    }

    /** The flight is over. */
    fun stopRecording() {
        recording = false
    }

    /** Nothing of it shows where it stands: a flyer is in its place, or on its way there. Read in the draw phase. */
    val covered: Boolean
        get() = hidden || awaited()

    /** Where it stands now, whatever is moving it, in [stage]'s coordinates. */
    fun liveRect(stage: LayoutCoordinates): Rect? {
        val own = coordinates?.takeIf { it.isAttached } ?: return null
        return stage.localBoundingBoxOf(own, clipBounds = false)
    }

    /**
     * Where it will stand when whatever moves its page has come to rest, in [stage]'s coordinates: measured from its
     * page's [root], which stands at the stage's origin at rest.
     */
    fun restRect(stage: LayoutCoordinates): Rect? {
        val own = coordinates?.takeIf { it.isAttached } ?: return null
        // Off a page there is nothing that moves it: where it stands is where it rests.
        val standing = root?.coordinates?.takeIf { it.isAttached } ?: stage
        return standing.localBoundingBoxOf(own, clipBounds = false)
    }

    /** Where a picture [aspect] wide for each unit of height stands when this end, in [box], shows it. */
    fun pictureIn(box: Rect, aspect: Float): Rect = crop?.let { croppedPicture(box, aspect, it) } ?: box
}

/**
 * This is [end] of a flight, on a page whose [root] it is measured from. Put it on the picture itself, inside the layer
 * that clips it, so where it reports is where it is drawn and what it records has no corner of its own.
 */
internal fun Modifier.flightEnd(end: FlightEnd, root: FlightRoot?): Modifier = this then FlightEndElement(end, root)

private data class FlightEndElement(private val end: FlightEnd, private val root: FlightRoot?) :
    ModifierNodeElement<FlightEndNode>() {
    override fun create() = FlightEndNode(end, root)

    override fun update(node: FlightEndNode) = node.update(end, root)

    override fun InspectorInfo.inspectableProperties() {
        name = "flightEnd"
    }
}

private class FlightEndNode(private var end: FlightEnd, private var root: FlightRoot?) :
    Modifier.Node(), DrawModifierNode, LayoutAwareModifierNode {

    override fun onAttach() {
        end.root = root
    }

    override fun onDetach() = forget(end)

    fun update(end: FlightEnd, root: FlightRoot?) {
        if (end !== this.end) forget(this.end)
        this.end = end
        this.root = root
        end.root = root
        invalidateDraw()
    }

    private fun forget(end: FlightEnd) {
        end.coordinates = null
        end.layer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        end.layer = null
        end.recorded = false
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        end.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        val end = end
        if (!end.recording) {
            if (!end.covered) drawContent()
            return
        }
        val layer = end.layer ?: requireGraphicsContext().createGraphicsLayer().also { end.layer = it }
        layer.record { this@draw.drawContent() }
        end.recorded = true
        if (!end.covered) drawLayer(layer)
    }
}

/**
 * What stands on [end]'s picture in its box (a card's foot shade, its logo or name): it flies with the picture,
 * recorded apart from it ([FlightEnd.overlay]), and is hidden with it. Put it on the box that holds them, as large as
 * the picture's own box.
 */
internal fun Modifier.flightOverlay(end: FlightEnd): Modifier = this then FlightOverlayElement(end)

private data class FlightOverlayElement(private val end: FlightEnd) : ModifierNodeElement<FlightOverlayNode>() {
    override fun create() = FlightOverlayNode(end)

    override fun update(node: FlightOverlayNode) = node.update(end)

    override fun InspectorInfo.inspectableProperties() {
        name = "flightOverlay"
    }
}

private class FlightOverlayNode(private var end: FlightEnd) : Modifier.Node(), DrawModifierNode {
    override fun onDetach() = forget(end)

    fun update(end: FlightEnd) {
        if (end !== this.end) forget(this.end)
        this.end = end
        invalidateDraw()
    }

    private fun forget(end: FlightEnd) {
        end.overlay?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        end.overlay = null
    }

    override fun ContentDrawScope.draw() {
        val end = end
        if (!end.recording) {
            if (!end.covered) drawContent()
            return
        }
        val layer = end.overlay ?: requireGraphicsContext().createGraphicsLayer().also { end.overlay = it }
        layer.record { this@draw.drawContent() }
        if (!end.covered) drawLayer(layer)
    }
}
