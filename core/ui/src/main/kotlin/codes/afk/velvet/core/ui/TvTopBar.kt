package codes.afk.velvet.core.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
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
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvNavIcon
import codes.afk.velvet.core.designsystem.tv.TvNavLabel
import kotlinx.collections.immutable.ImmutableList

/** Search and Settings are icons at the right; the others are text tabs in the middle. */
private val TopDestination.isIcon: Boolean
    get() = this == TopDestination.Search || this == TopDestination.Settings

/**
 * The TV's top bar (Marquee): the [brand] at the left, the pages as text tabs centred, Search and Settings as icons at
 * the right. No panel: the screen's artwork shows through, under the screen's own top shade. [current] is white, the
 * others secondary text; focus lifts the item.
 *
 * [navRequester] is attached to the current page: a screen asks for it when Up leaves its first row, so focus arrives
 * on the page the user is on. Down leaves for [contentRequester], which the screen attaches to its content so focus
 * returns to the item the user left, not to the first row.
 */
@Composable
public fun TvTopBar(
    brand: String,
    destinations: ImmutableList<TopDestination>,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    navRequester: FocusRequester,
    contentRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val pages = destinations.filter { !it.isIcon }
    val icons = destinations.filter { it.isIcon }
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = VelvetSpacing.tvEdge - VelvetSpacing.sm)
            .onPreviewKeyEvent { event -> event.isDown() && contentRequester.requestFocus() }
            .focusGroup(),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            brand,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = VelvetSpacing.sm),
            style = VelvetTheme.typography.brand,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            pages.forEach { NavItem(it, current, onSelect, navRequester) }
        }
        Row(
            Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icons.forEach { NavItem(it, current, onSelect, navRequester) }
        }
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
