package codes.afk.velvet.core.designsystem.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import codes.afk.velvet.core.designsystem.motion.Feels
import kotlin.math.max
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * The segments' one highlight: where the chosen segment was last placed (its aim), and the springs that carry the
 * highlight there. The aim is written as the segments are placed and read while drawing, so the highlight is drawn in
 * the very space the segments are laid out in.
 */
@Stable
internal class SegmentsHighlight {
    private var aimLeft by mutableFloatStateOf(Float.NaN)
    private var aimWidth by mutableFloatStateOf(0f)

    /** The inset the segments were placed at, in pixels. */
    private var edge = 0

    private val left = Animatable(0f)
    private val width = Animatable(0f)

    /** Whether the springs hold the highlight: until it first lands it is drawn at its aim. */
    private var landed = false

    /** Where the chosen segment was placed: [left] and [width] in the capsule's pixels, [edge] in from its sides. */
    fun aim(left: Float, width: Float, edge: Int) {
        aimLeft = left
        aimWidth = width
        this.edge = edge
    }

    /** No segment is chosen: no highlight. */
    fun clear() {
        aimLeft = Float.NaN
    }

    /**
     * Carries the highlight to every new aim on `Feels.Snap`, x and width together (Uta's tab bar). The first is taken
     * at once. A new choice while one is on its way retargets the springs in flight, so they keep their speed.
     */
    suspend fun follow(): Unit = coroutineScope {
        snapshotFlow { if (aimLeft.isNaN()) null else aimLeft to aimWidth }
            .filterNotNull()
            .collect { (toLeft, toWidth) ->
                if (!landed) {
                    left.snapTo(toLeft)
                    width.snapTo(toWidth)
                    landed = true
                } else {
                    launch { left.animateTo(toLeft, Feels.Snap.spec()) }
                    launch { width.animateTo(toWidth, Feels.Snap.spec()) }
                }
            }
    }

    fun DrawScope.drawHighlight(color: Color) {
        if (aimLeft.isNaN()) return
        val x = if (landed) left.value else aimLeft
        val wide = if (landed) width.value else aimWidth
        if (wide <= 0f) return
        // The capsule's inset in the same whole pixels the segments were placed at, on all four sides.
        val inset = edge.toFloat()
        val tall = size.height - inset * 2f
        drawRoundRect(color, Offset(x, inset), Size(wide, tall), CornerRadius(tall / 2f))
    }
}

/**
 * The segments side by side, [SegmentSizes.Inset] in from every side of the capsule, each as wide as its words. They
 * are as tall as the mock's 30 dp, or as their words where the font is larger: the capsule grows with them and is never
 * cut into. Tells [highlight] where the [chosen] one is placed. [GlassSegments] lays them out only where they fit.
 */
internal class SegmentsPolicy(private val highlight: SegmentsHighlight, private val chosen: Int) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val inset = SegmentSizes.Inset.roundToPx()
        val tall = segmentHeight(measurables)
        val placeables = measurables.map { it.measure(Constraints.fixedHeight(tall)) }
        val width = placeables.sumOf { it.width } + inset * 2
        return layout(constraints.constrainWidth(width), constraints.constrainHeight(tall + inset * 2)) {
            // Told while placing, never while a parent only asks how big this would be.
            if (chosen !in placeables.indices) highlight.clear()
            var x = inset
            placeables.forEachIndexed { index, placeable ->
                if (index == chosen) highlight.aim(x.toFloat(), placeable.width.toFloat(), inset)
                placeable.place(x, inset)
                x += placeable.width
            }
        }
    }

    /** The mock's 30 dp, or the words' height where the font is larger. */
    private fun Density.segmentHeight(measurables: List<Measurable>): Int {
        val least = SegmentSizes.Capsule.roundToPx() - SegmentSizes.Inset.roundToPx() * 2
        return measurables.fold(least) { most, segment -> max(most, segment.maxIntrinsicHeight(Constraints.Infinity)) }
    }
}
