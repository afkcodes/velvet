package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.phone.TabBar
import codes.afk.velvet.core.designsystem.phone.TabBarHeight
import codes.afk.velvet.core.designsystem.phone.TabBarItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** A page's end clears the bar by this much more (`.ph-page`'s `padding-bottom: 96px` over its 72 dp bar). */
private val PageEndRoom = 24.dp

/**
 * How much of the foot of a page the tab bar covers, and the room the mock leaves above it: a page under it ends its
 * scrolling content with this much space, so its last item scrolls clear of the bar.
 */
@Composable
public fun tabBarClearance(): Dp {
    val density = LocalDensity.current
    return TabBarHeight + PageEndRoom + with(density) { WindowInsets.navigationBars.getBottom(density).toDp() }
}

/**
 * The phone's navigation (Hanji's tab bar): the paper with a hairline on top across the foot of the screen, under the
 * navigation bar too, a column for each of the [destinations]; the [current] one in the accent's words with its solid
 * glyph. Put it last in the app's box, aligned to the bottom.
 */
@Composable
public fun PhoneTabBar(
    destinations: ImmutableList<TopDestination>,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items =
        remember(destinations) {
            destinations.map { TabBarItem(it.icon, it.label, "nav:${it.name}") }.toImmutableList()
        }
    TabBar(
        items = items,
        selectedIndex = destinations.indexOf(current),
        onSelect = { onSelect(destinations[it]) },
        modifier = modifier,
    )
}
