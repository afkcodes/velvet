package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.phone.TabBar
import codes.afk.velvet.core.designsystem.phone.TabBarItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The capsule stands this far above the bottom of the screen, as the mock draws it over the gesture handle. */
private val BottomGap = 22.dp

/** The page's end clears the capsule by this much, as the mock's `padding-bottom: 100px` does. */
private val PageEndClearance = 100.dp

/**
 * How much of the bottom of a page the floating navigation covers: a page under it ends its scrolling content with this
 * much space, so its last item can scroll clear of the capsule.
 */
@Composable
public fun tabBarClearance(): Dp {
    val density = LocalDensity.current
    return PageEndClearance + with(density) { WindowInsets.tappableElement.getBottom(density).toDp() }
}

/**
 * The phone's navigation: the frost [TabBar] floating 22 dp above the bottom of the screen (higher by the system's
 * navigation buttons where there are any; the gesture handle is not in the way), centred. The [current] tab is a pill
 * of the chrome's 10 % with its filled icon and its label; the others are their line icon alone, at 52 %. Choosing one
 * moves the pill and the labels as Uta's bar does. [backdrop] is the pages under it. Put it last in the app's box,
 * aligned to the bottom.
 */
@Composable
public fun PhoneTabBar(
    destinations: ImmutableList<TopDestination>,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val lift = with(density) { WindowInsets.tappableElement.getBottom(density).toDp() }
    val items =
        remember(destinations) {
            destinations.map { TabBarItem(it.icon, it.label, "nav:${it.name}") }.toImmutableList()
        }
    TabBar(
        items = items,
        selectedIndex = destinations.indexOf(current),
        onSelect = { onSelect(destinations[it]) },
        backdrop = backdrop,
        modifier = modifier.padding(bottom = BottomGap + lift),
    )
}
