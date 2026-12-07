package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/** One destination in a [TabBar]: its glyph, its name, and the tag tests find it by. */
@Immutable public data class TabBarItem(val icon: VelvetGlyph, val label: String, val testTag: String)

/**
 * How tall the tab bar is above the navigation bar (Hanji's `.vv-tabbar`: 72 with the mock's 16 dp of gesture area):
 * what a page under it leaves at its end, with the navigation bar's own height.
 */
public val TabBarHeight: Dp = 56.dp

private val Glyph = 24.dp
private val LabelGap = 4.dp

/** A tab's ink turns over .25 s (Uta's, which Hanji's bar keeps). */
private const val INK_MS = 250

/**
 * The phone's tab bar (Hanji's `TabBar`, ADR 0020): the paper itself with a hairline on top, no frost, across the foot
 * of the screen and under the navigation bar, a column for each page with its glyph and its name. The current one is in
 * the accent's `-text` with its solid glyph; the others are the dim ink with their outline. A choice turns the inks
 * over .25 s, read while drawing: nothing recomposes.
 *
 * @param onSelect the item tapped, whether or not it is already current: what a second tap means is the caller's.
 */
@Composable
public fun TabBar(
    items: ImmutableList<TabBarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VelvetTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .testTag("nav:bar")
            // The bar takes the touches that land between its tabs, so none reaches the page under it.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
            .drawBehind {
                drawRect(colors.bg)
                drawLine(colors.line, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx())
            }
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
            .height(TabBarHeight),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            TabItem(item, selected = index == selectedIndex, Modifier.weight(1f)) { onSelect(index) }
        }
    }
}

/** A tab: its glyph and its name, in the accent's words when chosen. */
@Composable
private fun TabItem(item: TabBarItem, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = VelvetTheme.colors
    val chosen = rememberEased(if (selected) 1f else 0f, INK_MS, Css.Ease)
    val ink = { lerp(colors.fgDim, colors.accentText, chosen.value.coerceIn(0f, 1f)) }
    Column(
        modifier
            .fillMaxHeight()
            .pressable(onClick, scale = PressScale.TAB, role = Role.Tab, contentDescription = item.label)
            .semantics { this.selected = selected }
            .testTag(item.testTag),
        verticalArrangement = Arrangement.spacedBy(LabelGap, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TabGlyph(item.icon, chosen = { chosen.value })
        BasicText(
            item.label,
            Modifier.clearAndSetSemantics {},
            style = VelvetTheme.type.tab,
            maxLines = 1,
            color = ink,
        )
    }
}

/**
 * The glyph: its outline in the dim ink and its solid in the accent's words, cross-faded by [chosen], read while
 * drawing with two colour filters made once.
 */
@Composable
private fun TabGlyph(icon: VelvetGlyph, chosen: () -> Float) {
    val colors = VelvetTheme.colors
    val line = rememberVectorPainter(icon.restVector)
    val solid = rememberVectorPainter(icon.activeVector)
    val rest = remember(colors) { ColorFilter.tint(colors.fgDim) }
    val on = remember(colors) { ColorFilter.tint(colors.accentText) }
    Spacer(
        Modifier.size(Glyph).drawBehind {
            val filled = chosen().coerceIn(0f, 1f)
            if (filled < 1f) with(line) { draw(size, 1f - filled, rest) }
            if (filled > 0f) with(solid) { draw(size, filled, on) }
        }
    )
}
