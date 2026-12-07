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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.TvFocusRow
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvPanelEnd
import codes.afk.velvet.core.designsystem.tv.TvPanelStart
import codes.afk.velvet.feature.detail.ui.MenuItem
import kotlinx.collections.immutable.ImmutableList

// The panel's rows as the sources' are: 14 past the panel's words to either side for their focus, 14 tall above and
// below their words; the glyph 21, 14 before its words; the rows 14 under the title.
private val RowBleed = 14.dp
private val RowPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
private val MenuTop = 14.dp
private val MenuGap = 14.dp
private val MenuIcon = 21.dp
private val ListFoot = 24.dp

/** What "⋯" offers, on TV: the title's name, then a row per action, each a glyph and its words. */
@Composable
internal fun ColumnScope.TvMenuPanel(title: String, items: ImmutableList<MenuItem>, onPick: (MenuItem) -> Unit) {
    val colors = VelvetTheme.colors
    BasicText(
        title,
        Modifier.padding(start = TvPanelStart, end = TvPanelEnd),
        style = VelvetTheme.type.title,
        color = { colors.fg },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Column(Modifier.padding(start = TvPanelStart - RowBleed, end = TvPanelEnd - RowBleed, top = MenuTop)) {
        items.forEach { item ->
            TvFocusRow({ onPick(item) }, Modifier.fillMaxWidth().testTag("menu:${item.label}")) { inks ->
                Row(
                    Modifier.padding(RowPadding),
                    horizontalArrangement = Arrangement.spacedBy(MenuGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VelvetIcon(item.icon, null, Modifier.size(MenuIcon), tint = colors.fgDim)
                    BasicText(item.label, style = VelvetTheme.type.body, color = inks.fg, maxLines = 1)
                }
            }
        }
    }
    Box(Modifier.height(ListFoot))
}
