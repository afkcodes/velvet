package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawModifierNode
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SPINNER_PERIOD_MS
import codes.afk.velvet.core.designsystem.component.SPINNER_START_DEGREES
import codes.afk.velvet.core.designsystem.component.SPINNER_SWEEP_DEGREES
import codes.afk.velvet.core.designsystem.focus.TV_FOCUS_SCALE
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The ring stands this far out from the circle it is around, at the circle's focused size. */
private val Gap = 2.dp

/** Its line, and the control's own dark, from the circle to a dp past the line. */
private val Line = 3.dp
private val BandSide = 1.dp

/** What is still to come: the words' ink at 22 %, as the phone's rings draw their track. */
private const val TRACK_ALPHA = .22f
private const val FULL_TURN = 360f

/**
 * A ring around a circle control while what it plays waits (Hanji over a picture, ADR 0020): on the control's own dark
 * ([VelvetColorScheme.over]) widened around it, a faint track and, in the exact accent, the share of the wait that is
 * done, clockwise from twelve o'clock ([fill], 0 to 1); while [fill] is null, as nothing can be measured yet, three
 * quarters of it turning once in 850 ms, as the spinner does. It stands outside the circle, clear of its size in focus,
 * so the glyph and the focus's fill stay as they are, and the ring is drawn over the control (and its glow). [fill] is
 * read while drawing: nothing composes as it fills or turns, and it has no layer of its own. Put it on the box the
 * circle fills, in a `StageTheme`.
 */
public fun Modifier.waitRing(colors: VelvetColorScheme, fill: () -> Float?): Modifier =
    this then WaitRingElement(colors, fill)

private data class WaitRingElement(val colors: VelvetColorScheme, val fill: () -> Float?) :
    ModifierNodeElement<WaitRingNode>() {
    override fun create() = WaitRingNode(colors, fill)

    override fun update(node: WaitRingNode) {
        node.update(colors, fill)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "waitRing"
    }
}

private class WaitRingNode(private var colors: VelvetColorScheme, private var fill: () -> Float?) :
    DelegatingNode(), ObserverModifierNode {
    private val turn = Animatable(0f)
    private var turning: Job? = null
    private var measured: State<Boolean> = measuredOf(fill)
    private val drawing = delegate(CacheDrawModifierNode { build() })

    override fun onAttach() {
        follow()
    }

    override fun onDetach() {
        turning = null
    }

    fun update(colors: VelvetColorScheme, fill: () -> Float?) {
        this.colors = colors
        this.fill = fill
        measured = measuredOf(fill)
        drawing.invalidateDrawCache()
        if (isAttached) follow()
    }

    override fun onObservedReadsChanged() {
        follow()
    }

    /** Turns while there is nothing to measure, and stops as soon as there is; told only when that changes. */
    private fun follow() {
        var measuring = false
        observeReads { measuring = measured.value }
        if (measuring) {
            turning?.cancel()
            turning = null
        } else if (turning == null) {
            turning = coroutineScope.launch {
                turn.snapTo(0f)
                turn.animateTo(1f, infiniteRepeatable(tween(SPINNER_PERIOD_MS, easing = LinearEasing)))
            }
        }
    }

    private fun CacheDrawScope.build(): DrawResult {
        val line = Line.toPx()
        val circle = size.minDimension / 2f
        val radius = circle * TV_FOCUS_SCALE + Gap.toPx() + line / 2f
        // The dark reaches from the circle at rest to just past the ring: at rest one disc with the ring in its rim,
        // as the phone's buffer disc; in focus a dark line between the accent's fill and the accent's ring.
        val outer = radius + line / 2f + BandSide.toPx()
        val bandRadius = (circle + outer) / 2f
        val band = Stroke(outer - circle)
        val track = Stroke(line)
        val arc = Stroke(line, cap = StrokeCap.Round)
        val topLeft = Offset(size.width / 2f - radius, size.height / 2f - radius)
        val box = Size(radius * 2f, radius * 2f)
        val ground = colors.over
        val trackInk = colors.onScrim.copy(alpha = TRACK_ALPHA)
        val accent = colors.accent
        return onDrawWithContent {
            drawCircle(ground, bandRadius, center, style = band)
            drawContent()
            drawCircle(trackInk, radius, center, style = track)
            val done = fill()
            if (done == null) {
                rotate(turn.value * FULL_TURN) {
                    drawArc(accent, SPINNER_START_DEGREES, SPINNER_SWEEP_DEGREES, false, topLeft, box, style = arc)
                }
            } else if (done > 0f) {
                drawArc(
                    accent,
                    SPINNER_START_DEGREES,
                    FULL_TURN * done.coerceAtMost(1f),
                    false,
                    topLeft,
                    box,
                    style = arc,
                )
            }
        }
    }
}

/** Whether [fill] has something to show: told only when that changes, not with each of its ticks. */
private fun measuredOf(fill: () -> Float?): State<Boolean> = derivedStateOf { fill() != null }
