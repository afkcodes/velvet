package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

private val CapsuleHeight = 48.dp
private val CapsuleInset = 4.dp
private val TabHeight = 40.dp
private val TabMinWidth = 50.dp
private val TabGlyph = 22.dp
private val TabGap = 7.dp
private val CurrentPadding = PaddingValues(start = 13.dp, end = 16.dp)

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
 * The phone's navigation: a capsule of frost floating 22 dp above the bottom of the screen (higher by the system's
 * navigation buttons where there are any; the gesture handle is not in the way), centred, 48 dp tall. The [current] tab
 * is a pill of the chrome's 10 % with its filled icon and its label; the others are their line icon alone, at 52 %.
 * [backdrop] is the pages under it. Put it last in the app's box, aligned to the bottom centre.
 */
@Composable
public fun PhoneTabBar(
    destinations: ImmutableList<TopDestination>,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val buttons = WindowInsets.tappableElement.getBottom(LocalDensity.current)
    val lift = with(LocalDensity.current) { buttons.toDp() }
    Row(
        modifier
            .padding(bottom = BottomGap + lift)
            .height(CapsuleHeight)
            .frostGlass(backdrop)
            .padding(horizontal = CapsuleInset)
            .testTag("nav:bar")
    ) {
        destinations.forEach { destination ->
            Tab(destination, destination == current) { onSelect(destination) }
        }
    }
}

@Composable
private fun Tab(destination: TopDestination, selected: Boolean, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed = interactions.collectIsPressedAsState().value
    // The tab takes touches over the capsule's whole height (48 dp); its pill is the 40 dp inside.
    Box(
        Modifier.fillMaxHeight()
            .clickable(interactionSource = interactions, indication = null, role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) {
                this.selected = selected
                contentDescription = destination.label
            }
            .testTag("nav:${destination.name}"),
        contentAlignment = Alignment.Center,
    ) {
        TabPill(destination, selected, pressed)
    }
}

@Composable
private fun TabPill(destination: TopDestination, selected: Boolean, pressed: Boolean) {
    val color = if (selected) VelvetColors.chrome else VelvetColors.chrome2
    Row(
        Modifier.height(TabHeight)
            .defaultMinSize(minWidth = TabMinWidth)
            .background(if (selected) VelvetColors.chromeOn else Color.Transparent, VelvetShapes.pill)
            .then(if (selected) Modifier.padding(CurrentPadding) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(TabGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(destination.icon, null, Modifier.size(TabGlyph), tint = color, active = selected || pressed)
        if (selected) {
            BasicText(
                destination.label,
                Modifier.clearAndSetSemantics {},
                style = VelvetTheme.typography.navLabel,
                color = { color },
            )
        }
    }
}
