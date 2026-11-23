package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.phone.GroupCard
import codes.afk.velvet.core.designsystem.phone.GroupLabel
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.Dot
import codes.afk.velvet.feature.settings.ui.SettingsRow
import kotlinx.collections.immutable.ImmutableList

/** `.group`: 22 dp above each group, 16 dp in. */
private val GroupTop = 22.dp

/**
 * One group of the phone's settings (`.group`): its [title], already uppercase, and its [rows] on a quiet card, a rule
 * between each two. Holding a row with a menu opens it with [onMenu].
 */
@Composable
internal fun SettingsGroup(
    title: String,
    rows: ImmutableList<SettingsRow>,
    onMenu: (Choice) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(start = Gutter, end = Gutter, top = GroupTop)) {
        GroupLabel(title)
        GroupCard {
            rows.forEachIndexed { index, row -> PhoneRow(row, ruled = index > 0, onMenu) }
        }
    }
}

@Composable
private fun PhoneRow(row: SettingsRow, ruled: Boolean, onMenu: (Choice) -> Unit) {
    val tag = Modifier.testTag("settings:${row.key}")
    when (row) {
        is SettingsRow.Value ->
            GroupRow(
                row.title,
                tag,
                icon = row.icon,
                detail = row.detail,
                ruled = ruled,
                onClick = row.onClick.takeIf { row.chevron },
                onLongClick = row.menu?.let { menu -> { onMenu(menu) } },
            ) {
                GroupValue(row.value, dot = row.dot?.color(), chevron = row.chevron)
            }
        is SettingsRow.Toggle -> {
            // The switch's thumb widens while its row is pressed, as Uta's does.
            val press = remember { PressSource() }
            GroupRow(
                row.title,
                tag,
                icon = row.icon,
                detail = row.detail,
                ruled = ruled,
                onClick = { row.onToggle(!row.on) },
                press = press,
            ) {
                GroupSwitch(row.on, press = press)
            }
        }
        is SettingsRow.Add -> GroupRow(row.title, tag, ruled = ruled, onClick = row.onClick)
    }
}

private fun Dot.color() = if (this == Dot.Ok) VelvetColors.ok else VelvetColors.warn
