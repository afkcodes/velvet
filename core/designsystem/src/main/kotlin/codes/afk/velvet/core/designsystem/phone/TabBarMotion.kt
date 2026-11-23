package codes.afk.velvet.core.designsystem.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import codes.afk.velvet.core.designsystem.motion.Feels
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What the tab bar's springs hold: one a tab for how open it is, and the highlight's x and width. */
@Stable
internal class TabBarMotion {
    private var opens: Array<Animatable<Float, *>> = emptyArray()
    var wholeWidths = FloatArray(0)
    val highlightX = Animatable(0f)
    val highlightWidth = Animatable(0f)
    private var chosen = -1
    private var inset = 0f
    private var closed = 0f
    private var seated by mutableFloatStateOf(0f)

    fun ensure(count: Int, selected: Int) {
        if (opens.size == count) return
        opens = Array(count) { Animatable(if (it == selected) 1f else 0f) }
        wholeWidths = FloatArray(count)
        chosen = -1
    }

    fun open(index: Int): Float = opens[index].value

    /** Called from measure, with the numbers only known there. */
    fun settle(inset: Float, closed: Float) {
        this.inset = inset
        this.closed = closed
        seated = inset
    }

    /** Where the highlight stands for [index]: every tab before it closed. */
    private fun targetX(index: Int): Float = inset + closed * index

    suspend fun choose(index: Int) {
        // The widths are known after the first measure, a frame after this first runs.
        if (chosen == -1) {
            snapshotFlow { seated }.first { it > 0f }
            highlightX.snapTo(targetX(index))
            highlightWidth.snapTo(wholeWidths[index])
            chosen = index
            return
        }
        if (index == chosen) return
        chosen = index
        coroutineScope {
            opens.forEachIndexed { i, open ->
                launch { open.animateTo(if (i == index) 1f else 0f, Feels.Snap.progress()) }
            }
            launch { highlightX.animateTo(targetX(index), Feels.Snap.spec()) }
            launch { highlightWidth.animateTo(wholeWidths[index], Feels.Snap.spec()) }
        }
    }
}

/**
 * Where a tab's glyph and label stand, as far open as it is. Its intrinsic width is its label's own, which is what the
 * bar reads to know how wide this tab opens.
 */
internal class TabItemPolicy(private val open: () -> Float, private val labelAlpha: () -> Float) : MeasurePolicy {

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val glyph = measurables[0].measure(Constraints())
        val label = measurables[1].measure(Constraints())
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val closedStart = (width - glyph.width) / 2
        val padStart = TabBarSizes.OnPaddingStart.roundToPx()
        val gap = TabBarSizes.LabelGap.roundToPx()
        val whole =
            max(
                TabBarSizes.TabMinWidth.roundToPx(),
                padStart + glyph.width + gap + label.width + TabBarSizes.OnPaddingEnd.roundToPx(),
            )
        val openStart = padStart + (width - whole).coerceAtLeast(0) / 2
        val t = open().coerceIn(0f, 1f)
        val glyphX = (closedStart + (openStart - closedStart) * t).roundToInt()
        return layout(width, height) {
            glyph.place(glyphX, (height - glyph.height) / 2)
            // Over the tab's edge while it opens: its opacity is what reveals it, where the design's max-width cut it.
            if (labelAlpha() > 0f || t > 0f) label.place(glyphX + glyph.width + gap, (height - label.height) / 2)
        }
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        measurables[1].maxIntrinsicWidth(height)
}
