package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList

/** One destination in a [TabBar]: its glyph, its name, and the tag tests find it by. */
@Immutable public data class TabBarItem(val icon: VelvetGlyph, val label: String, val testTag: String)

internal object TabBarSizes {
    // 52 and 44, not Uta's 48 and 40: the owner, 2026-11-23, "increase the height of the bottom nav a bit".
    val CapsuleHeight = 52.dp
    val CapsuleInset = 4.dp
    val TabHeight = 44.dp
    val TabMinWidth = 50.dp
    val Glyph = 22.dp
    val LabelGap = 7.dp
    val OnPaddingStart = 13.dp
    val OnPaddingEnd = 16.dp

    /** Uta's: the label's opacity over .22 s, the glyph's ink over .25 s. */
    const val LABEL_FADE_MS = 220
    const val INK_MS = 250
}

/**
 * The phone's floating tab bar: a capsule of frost with a glyph for each page, and only the chosen one says its name.
 * It moves as Uta's does: one highlight travels between the tabs on `Feels.Snap`, x and width together; the chosen
 * tab's label opens on the same spring and the old one's closes, while the label's opacity goes over .22 s and the
 * glyph's ink over .25 s. The glyph goes from its outline to its solid on that same .25 s, a cross-fade, and fills
 * under the finger too (ADR 0015).
 *
 * **Only this bar re-lays out, and only while a choice lands**: what a finger can press follows a tab's width, so the
 * measure reads the springs, but the bar reports the same size whatever they say. Colours, opacities and the highlight
 * are read in the draw phase. Nothing recomposes.
 *
 * @param onSelect the item tapped, whether or not it is already current: what a second tap means is the caller's.
 * @param backdrop what the glass blurs: the pages under it.
 */
@Composable
public fun TabBar(
    items: ImmutableList<TabBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val motion = remember { TabBarMotion() }
    motion.ensure(items.size, selectedIndex)
    LaunchedEffect(selectedIndex) { motion.choose(selectedIndex) }
    Layout(
        modifier = modifier,
        content = {
            // The capsule draws the glass and takes the touches its padding would otherwise let through to the page.
            Spacer(
                Modifier.layoutId(CAPSULE)
                    .testTag("nav:bar")
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                    .frostGlass(backdrop)
                    .drawBehind {
                        val inset = TabBarSizes.CapsuleInset.toPx()
                        drawRoundRect(
                            color = VelvetColors.chromeOn,
                            topLeft = Offset(motion.highlightX.value, inset),
                            size = Size(motion.highlightWidth.value, size.height - inset * 2f),
                            cornerRadius = CornerRadius((size.height - inset * 2f) / 2f),
                        )
                    }
            )
            items.forEachIndexed { index, item ->
                TabItem(item, selected = index == selectedIndex, open = { motion.open(index) }) { onSelect(index) }
            }
        },
    ) { measurables, constraints ->
        val inset = TabBarSizes.CapsuleInset.roundToPx()
        val closed = TabBarSizes.TabMinWidth.roundToPx()
        val tabs = measurables.drop(1)
        val widths = IntArray(tabs.size)
        var total = inset * 2
        tabs.forEachIndexed { index, tab ->
            val whole = max(closed, tabWholeWidth(tab.maxIntrinsicWidth(TabBarSizes.TabHeight.roundToPx())))
            motion.wholeWidths[index] = whole.toFloat()
            widths[index] = (closed + (whole - closed) * motion.open(index)).roundToInt().coerceAtLeast(closed)
            total += widths[index]
        }
        motion.settle(inset.toFloat(), closed.toFloat())
        val height = TabBarSizes.CapsuleHeight.roundToPx()
        val width = constraints.maxWidth.takeIf { it != Constraints.Infinity } ?: total
        val placeables = tabs.mapIndexed { i, tab ->
            tab.measure(Constraints.fixed(widths[i], TabBarSizes.TabHeight.roundToPx()))
        }
        val capsule = measurables.first().measure(Constraints.fixed(total, height))
        layout(width, height) {
            val left = (width - total) / 2
            capsule.place(left, 0)
            var x = left + inset
            placeables.forEach { placeable ->
                placeable.place(x, inset)
                x += placeable.width
            }
        }
    }
}

/** A tab's whole width when chosen, from its label's own width: padding, glyph, gap, label. */
private fun androidx.compose.ui.unit.Density.tabWholeWidth(label: Int): Int =
    TabBarSizes.OnPaddingStart.roundToPx() +
        TabBarSizes.Glyph.roundToPx() +
        TabBarSizes.LabelGap.roundToPx() +
        label +
        TabBarSizes.OnPaddingEnd.roundToPx()

/** A tab: a glyph, and its label behind a width that opens. */
@Composable
private fun TabItem(item: TabBarItem, selected: Boolean, open: () -> Float, onClick: () -> Unit) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source).value
    val ink = rememberEased(if (selected) 1f else 0f, TabBarSizes.INK_MS, Css.Ease)
    val fill = rememberEased(if (selected || pressed) 1f else 0f, TabBarSizes.INK_MS, Css.Ease)
    val labelAlpha = rememberEased(if (selected) 1f else 0f, TabBarSizes.LABEL_FADE_MS, Css.Ease)
    Layout(
        measurePolicy = remember(open, labelAlpha) { TabItemPolicy(open, { labelAlpha.value }) },
        modifier =
            Modifier.pressable(
                    onClick,
                    scale = PressScale.TAB,
                    role = Role.Tab,
                    contentDescription = item.label,
                    source = source,
                )
                .semantics { this.selected = selected }
                .testTag(item.testTag),
        content = {
            TabGlyph(item.icon, ink = { ink.value }, fill = { fill.value })
            BasicText(
                item.label,
                Modifier.clearAndSetSemantics {}
                    .graphicsLayer {
                        alpha = labelAlpha.value
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        clip = false
                    },
                style = VelvetTheme.typography.navLabel,
                maxLines = 1,
                color = { tabInk(ink.value) },
            )
        },
    )
}

/**
 * The glyph: its outline and its solid, cross-faded by [fill], in the chrome's warm bone at the strength [ink] says.
 * Both read while drawing, with one colour filter made once.
 */
@Composable
private fun TabGlyph(icon: VelvetGlyph, ink: () -> Float, fill: () -> Float) {
    val line = rememberVectorPainter(icon.restVector)
    val solid = rememberVectorPainter(icon.activeVector)
    val tint = remember { ColorFilter.tint(VelvetColors.chrome) }
    Spacer(
        Modifier.size(TabBarSizes.Glyph).drawBehind {
            val strength = tabInk(ink()).alpha
            val filled = fill().coerceIn(0f, 1f)
            if (filled < 1f) with(line) { draw(size, strength * (1f - filled), tint) }
            if (filled > 0f) with(solid) { draw(size, strength * filled, tint) }
        }
    )
}

/** The chrome's quiet bone to its full bone: the tab's colour as it is chosen. */
internal fun tabInk(selected: Float): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.lerp(VelvetColors.chrome2, VelvetColors.chrome, selected.coerceIn(0f, 1f))

private const val CAPSULE = "capsule"
