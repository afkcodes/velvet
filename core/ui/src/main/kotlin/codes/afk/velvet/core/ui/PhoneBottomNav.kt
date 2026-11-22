package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/** 56 dp is above the 48 dp minimum touch target, and room for an icon over a label. */
private val BarHeight = 56.dp
private val IconSize = 23.dp

/**
 * The phone's bottom navigation: an icon over a label for each of [destinations], [current] in white with its filled
 * icon, the others in the dimmest readable grey. The bar is solid black over a hairline and keeps clear of the system
 * navigation bar (edge to edge), so a screen above it needs no inset of its own at the bottom. Every item is at least
 * 56 dp tall and a quarter of the width.
 */
@Composable
public fun PhoneBottomNav(
    destinations: ImmutableList<TopDestination>,
    current: TopDestination,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().background(VelvetColors.ground)) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(VelvetColors.line))
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            destinations.forEach { destination ->
                BarItem(destination, destination == current, { onSelect(destination) })
            }
        }
    }
}

@Composable
private fun RowScope.BarItem(destination: TopDestination, selected: Boolean, onClick: () -> Unit) {
    val color: Color = if (selected) VelvetColors.fg else VelvetColors.fg3
    Column(
        Modifier.weight(1f)
            .heightIn(min = BarHeight)
            .testTag("nav:${destination.name}")
            .semantics { this.selected = selected }
            .clickable(role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        VelvetIcon(
            destination.icon,
            contentDescription = null,
            modifier = Modifier.size(IconSize),
            active = selected,
            tint = color,
        )
        BasicText(destination.label, style = VelvetTheme.typography.navLabel, color = { color })
    }
}
