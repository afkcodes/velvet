package codes.afk.velvet.core.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.tv.TvNavIcon
import codes.afk.velvet.core.designsystem.tv.TvNavLabel
import kotlinx.collections.immutable.ImmutableList

/** Search and Settings are icons; the others are words. */
private val TopDestination.isIcon: Boolean
    get() = this == TopDestination.Search || this == TopDestination.Settings

/**
 * The TV's top navigation: light type over the artwork, Search first, then the pages, Settings at the right. No panel;
 * the screen's artwork shows through. [current] is white, the others 60%; focus adds an underline in the title's tint.
 *
 * [navRequester] is attached to the current page: a screen asks for it when Up leaves its first row, so focus arrives
 * on the page the user is on. Down leaves for [contentRequester], which the screen attaches to its rows so focus
 * returns to the item the user left, not to the first row.
 */
@Composable
public fun TvTopNav(
    destinations: ImmutableList<TopDestination>,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    navRequester: FocusRequester,
    contentRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val leading = destinations.filter { it == TopDestination.Search }
    val pages = destinations.filter { !it.isIcon }
    val trailing = destinations.filter { it == TopDestination.Settings }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = VelvetSpacing.tvEdge - VelvetSpacing.sm)
            .onPreviewKeyEvent { event -> event.isDown() && contentRequester.requestFocus() }
            .focusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xs),
    ) {
        (leading + pages).forEach { NavItem(it, current, onSelect, navRequester) }
        Spacer(Modifier.weight(1f))
        trailing.forEach { NavItem(it, current, onSelect, navRequester) }
    }
}

private fun KeyEvent.isDown(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionDown

@Composable
private fun NavItem(
    destination: TopDestination,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    navRequester: FocusRequester,
) {
    val isCurrent = destination == current
    val modifier =
        Modifier.testTag("nav:${destination.name}")
            .then(if (isCurrent) Modifier.focusRequester(navRequester) else Modifier)
    if (destination.isIcon) {
        TvNavIcon(destination.icon, destination.label, isCurrent, { onSelect(destination) }, modifier)
    } else {
        TvNavLabel(destination.label, isCurrent, { onSelect(destination) }, modifier)
    }
}
