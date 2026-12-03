package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.feature.detail.ui.MenuItem
import kotlinx.collections.immutable.ImmutableList

// The TV mock's `.panel`: its words 32 in; the releases 16 in, 4 apart, each 12 by 16 inside.
private val PanelSide = 32.dp
private val ListSide = 16.dp
private val RowGap = 4.dp
private val RowPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
private val ListFoot = 24.dp
private val MenuGap = 14.dp
private val MenuIcon = 21.dp

/** What "⋯" offers, on TV: a row per action, each a glyph and its words. */
@Composable
internal fun ColumnScope.TvMenuPanel(title: String, items: ImmutableList<MenuItem>, onPick: (MenuItem) -> Unit) {
    BasicText(
        title,
        Modifier.padding(horizontal = PanelSide),
        style = VelvetTheme.typography.sectionTitle,
        maxLines = 1,
    )
    Column(
        Modifier.padding(start = ListSide, end = ListSide, top = MenuGap),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        items.forEach { item ->
            TvListRow({ onPick(item) }, Modifier.fillMaxWidth().testTag("menu:${item.label}")) {
                Row(
                    Modifier.padding(RowPadding),
                    horizontalArrangement = Arrangement.spacedBy(MenuGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VelvetIcon(item.icon, null, Modifier.size(MenuIcon), tint = VelvetColors.fg2)
                    BasicText(item.label, style = VelvetTheme.typography.sheetAction)
                }
            }
        }
    }
    Box(Modifier.height(ListFoot))
}
