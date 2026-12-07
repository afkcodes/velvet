package codes.afk.velvet.core.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

// `.th-nav`: 40 tall, 48 in from each side; the tabs 6 apart in the middle, Search and Settings 10 apart at the end.
private val BarHeight = 40.dp
private val TabGap = 6.dp
private val ToolGap = 10.dp

/** Search and Settings are icons at the right; the others are text tabs in the middle. */
private val TopDestination.isIcon: Boolean
    get() = this == TopDestination.Search || this == TopDestination.Settings

/**
 * The TV's top bar (`.th-nav`): the [brand] at the left, the pages as pills centred, the [current] one chosen
 * (accent-soft, its words in the accent's), and Search and Settings as circles at the right. No panel: the screen's
 * ground or picture shows through. Over a picture ([onPicture]) the circles carry their own dark, as every control on a
 * picture does; a screen draws it in its stage's colours there (`StageTheme`). Focus is the one TV treatment, filled
 * with the title's colour where the screen gives one.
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
    onPicture: Boolean = false,
) {
    val pages = destinations.filter { !it.isIcon }
    val icons = destinations.filter { it.isIcon }
    val ink = VelvetTheme.colors.fg
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = VelvetSpacing.tvEdge)
            .height(BarHeight)
            .onPreviewKeyEvent { event -> event.isDown() && contentRequester.requestFocus() }
            .focusGroup(),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(brand, Modifier.align(Alignment.CenterStart), style = VelvetTheme.type.brand, color = { ink })
        Row(horizontalArrangement = Arrangement.spacedBy(TabGap), verticalAlignment = Alignment.CenterVertically) {
            pages.forEach { NavItem(it, current, onSelect, navRequester, onPicture) }
        }
        Row(
            Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(ToolGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icons.forEach { NavItem(it, current, onSelect, navRequester, onPicture) }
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
    onPicture: Boolean,
) {
    val isCurrent = destination == current
    val modifier =
        Modifier.testTag("nav:${destination.name}")
            .then(if (isCurrent) Modifier.focusRequester(navRequester) else Modifier)
    if (destination.isIcon) {
        TvNavIcon(destination.icon, destination.label, isCurrent, { onSelect(destination) }, modifier, onPicture)
    } else {
        TvNavLabel(destination.label, isCurrent, { onSelect(destination) }, modifier)
    }
}
