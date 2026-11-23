package codes.afk.velvet.core.designsystem.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// `.seg2`: a capsule of frost 36 tall with 3 dp inside it; each segment 30 tall, 14 dp each side of its words.
private val ControlHeight = 36.dp
private val ControlInset = 3.dp
private val SegmentPadding = 14.dp

/** The segment's ink turns as a tab's does, over .25 s. */
private const val INK_MS = 250

/**
 * A choice of a few [labels] in a capsule of frost over [backdrop] (`.seg2`: All, Movies, Series). The [selected] one
 * stands on the chrome's 10 % in semibold chrome; the others are the chrome at 52 %. One highlight travels to the new
 * choice on `Feels.Snap`, x and width together, as Uta's tab bar's does, read while drawing. Each segment takes touches
 * over the capsule's whole height and goes down as a tab does.
 */
@Composable
public fun SegmentedControl(
    labels: ImmutableList<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val highlight = remember(labels.size) { SegmentHighlight(labels.size, selected) }
    LaunchedEffect(highlight, selected) { highlight.moveTo(selected) }
    Row(
        modifier.height(ControlHeight).frostGlass(backdrop).padding(horizontal = ControlInset).drawBehind {
            with(highlight) { draw() }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            Segment(label, index == selected, { onSelect(index) }, Modifier.onPlaced { highlight.place(index, it) })
        }
    }
}

@Composable
private fun Segment(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = rememberEased(if (selected) 1f else 0f, INK_MS, Css.Ease)
    val style = VelvetTheme.typography.segment
    Box(
        modifier
            .pressable(onClick, scale = PressScale.TAB, role = Role.Tab)
            .semantics { this.selected = selected }
            .fillMaxHeight()
            .padding(horizontal = SegmentPadding),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            label,
            style = if (selected) style.copy(fontWeight = FontWeight.SemiBold) else style,
            color = { lerp(VelvetColors.chrome2, VelvetColors.chrome, ink.value) },
            maxLines = 1,
        )
    }
}

/** Where each segment stands, and the highlight that travels between them. */
@Stable
private class SegmentHighlight(count: Int, initial: Int) {
    private val lefts = FloatArray(count)
    private val widths = FloatArray(count)
    private val x = Animatable(0f)
    private val width = Animatable(0f)

    /** The segment the highlight rests on: it changes only once the highlight has gone there. */
    private var rest by mutableStateOf(initial)

    /** True while the highlight travels; at rest it is drawn where [rest] stands. */
    private var moving by mutableStateOf(false)

    fun place(index: Int, coordinates: LayoutCoordinates) {
        lefts[index] = coordinates.positionInParent().x
        widths[index] = coordinates.size.width.toFloat()
    }

    /** The choice is now [index]: the highlight goes there from the one it rests on. */
    suspend fun moveTo(index: Int) {
        val from = rest
        if (from == index) return
        if (from !in lefts.indices || widths[from] == 0f) {
            rest = index
            return
        }
        x.snapTo(lefts[from])
        width.snapTo(widths[from])
        moving = true
        try {
            coroutineScope {
                launch { x.animateTo(lefts[index], Feels.Snap.spec()) }
                launch { width.animateTo(widths[index], Feels.Snap.spec()) }
            }
        } finally {
            rest = index
            moving = false
        }
    }

    fun DrawScope.draw() {
        val at = rest
        if (at !in lefts.indices) return
        val left = if (moving) x.value else lefts[at]
        val wide = if (moving) width.value else widths[at]
        if (wide <= 0f) return
        val inset = ControlInset.toPx()
        val height = size.height - inset * 2f
        drawRoundRect(
            VelvetColors.chromeOn,
            topLeft = Offset(left, inset),
            size = Size(wide, height),
            cornerRadius = CornerRadius(height / 2f),
        )
    }
}
