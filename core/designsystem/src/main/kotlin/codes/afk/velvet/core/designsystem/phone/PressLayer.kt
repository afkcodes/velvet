package codes.afk.velvet.core.designsystem.phone

import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.SemanticsModifierNode
import androidx.compose.ui.node.invalidateSemantics
import androidx.compose.ui.node.requireView
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.PressScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal data class PressLayerElement(
    private val source: PressSource,
    private val scale: Float,
    private val spokenName: String?,
    private val followsFinger: Boolean,
) : ModifierNodeElement<PressLayerNode>() {

    override fun create(): PressLayerNode = PressLayerNode(source, scale, spokenName, followsFinger)

    override fun update(node: PressLayerNode) {
        node.update(source, scale, spokenName, followsFinger)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressLayer"
        properties["scale"] = scale
    }
}

/**
 * The pressed look: scale on a layer, made on the first press. Until then the content is placed without a layer, which
 * draws the same pixels and costs none; from the first press it is placed with one whose block reads the spring, so a
 * press redraws the layer's properties and nothing else.
 *
 * **It goes down as the finger lands.** The click handling, inside anything that scrolls, says nothing for the
 * platform's 100 ms tap timeout, and of a shorter tap says "pressed" and "released" together as the finger lifts: a
 * card either dipped late and at once, or not at all. So this reads the finger itself, and lets go when it lifts or
 * when what scrolls takes it. A row does not move, so it waits, or every scroll would wash the row it began on.
 *
 * @param followsFinger there is a finger to follow here: an enabled surface with its own click handling.
 */
internal class PressLayerNode(
    private var source: PressSource,
    private var scale: Float,
    private var spokenName: String?,
    private var followsFinger: Boolean,
) : Modifier.Node(), LayoutModifierNode, SemanticsModifierNode, PointerInputModifierNode {

    /** The press in force is this finger's, and it ends when the finger does. */
    private var finger = false

    private val spring = PressSpring()

    private val layerBlock: GraphicsLayerScope.() -> Unit = {
        scaleX = PressScale.scaleAt(spring.value, scale)
        scaleY = scaleX
    }

    override fun onAttach() {
        source.layer = this
    }

    override fun onDetach() {
        if (source.layer === this) source.layer = null
        spring.reset()
        finger = false
    }

    /** A recycled surface starts at rest, as a new one does. */
    override fun onReset() {
        spring.reset()
        finger = false
    }

    fun update(source: PressSource, scale: Float, spokenName: String?, followsFinger: Boolean) {
        if (source !== this.source) {
            if (this.source.layer === this) this.source.layer = null
            this.source = source
            if (isAttached) source.layer = this
        }
        this.scale = scale
        this.followsFinger = followsFinger
        if (spokenName != this.spokenName) {
            this.spokenName = spokenName
            invalidateSemantics()
        }
    }

    override fun SemanticsPropertyReceiver.applySemantics() {
        spokenName?.let { contentDescription = it }
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        when (pass) {
            PointerEventPass.Initial -> Unit
            // After anything inside it, which has the finger if it took it: a card's own button.
            PointerEventPass.Main ->
                if (followsFinger && !finger && pointerEvent.landsUntaken()) {
                    finger = true
                    press(true)
                    if (scale >= 1f) drawWhile(requireView()) { finger }
                }
            // After what scrolls, which by now has taken it if it is going to.
            PointerEventPass.Final -> if (finger && pointerEvent.liftsOrIsTaken()) fingerGone()
        }
    }

    override fun onCancelPointerInput() {
        if (finger) fingerGone()
    }

    private fun fingerGone() {
        finger = false
        press(false)
    }

    fun press(down: Boolean) {
        if (isAttached && scale < 1f) spring.press(coroutineScope, down)
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            if (spring.made) placeable.placeWithLayer(0, 0, layerBlock = layerBlock) else placeable.place(0, 0)
        }
    }
}

/** The 0-to-1 value of a press: made on the first press, down on `Css.EaseOut`, back on `Feels.Press`. */
private class PressSpring {
    // State, so the layer's block and the placement both follow it.
    private var spring: Animatable<Float, AnimationVector1D>? by mutableStateOf(null)

    /** Which way the press last went: being told again of what is already so changes nothing. */
    private var down = false

    val value: Float
        get() = spring?.value ?: 0f

    val made: Boolean
        get() = spring != null

    fun reset() {
        spring = null
        down = false
    }

    fun press(scope: CoroutineScope, down: Boolean) {
        if (down == this.down) return
        this.down = down
        val value = spring ?: Animatable(0f).also { spring = it }
        // A new animateTo on the same Animatable takes over from the one in flight: the reversal is continuous.
        scope.launch {
            if (down) {
                value.animateTo(1f, tween(PressScale.DOWN_MS, easing = Css.EaseOut))
            } else {
                value.animateTo(0f, Feels.Press.progress())
            }
        }
    }
}

private fun PointerEvent.landsUntaken(): Boolean = type == PointerEventType.Press && changes.none { it.isConsumed }

private fun PointerEvent.liftsOrIsTaken(): Boolean =
    type != PointerEventType.Press && changes.any { it.isConsumed || !it.pressed }

/**
 * What does not move when pressed (a row) asks for frames while the finger is on it, which change no pixel: with
 * nothing to draw, the page that opened ran on the phone's small cores, and Uta measured every few frames three to four
 * times as long. Not past [DRAWS_FOR_MS]: a finger left resting is not about to open anything.
 */
private fun Modifier.Node.drawWhile(view: View, fingerOn: () -> Boolean) {
    coroutineScope.launch {
        val landed = withFrameNanos { it }
        while (fingerOn() && withFrameNanos { it } - landed < DRAWS_FOR_MS * NANOS_A_MILLI) view.invalidate()
    }
}

/** A little past the 400 ms a long press takes to be one; a tap is over well before it. */
private const val DRAWS_FOR_MS = 500L
private const val NANOS_A_MILLI = 1_000_000L
