package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.designsystem.hanji.StatusPill
import codes.afk.velvet.core.designsystem.phone.GroupPlace
import codes.afk.velvet.core.designsystem.phone.GroupRow
import codes.afk.velvet.core.designsystem.phone.GroupSwitch
import codes.afk.velvet.core.designsystem.phone.GroupValue
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.glyph

/**
 * One row of the phone's settings (Hanji's settings row), its [place] in its group's card: its title and the line under
 * it, and at its end its value (a status pill where it says one, or words in a status's ink) and the chevron, or its
 * switch. A tap opens its choice or flips its switch; holding a row with a menu (an add-on's order and removal) opens
 * it with [onMenu].
 */
@Composable
internal fun PhoneRow(row: SettingsRow, place: GroupPlace, onMenu: (Choice) -> Unit, modifier: Modifier = Modifier) {
    val tagged = modifier.testTag("settings:${row.key}")
    when (row) {
        is SettingsRow.Value ->
            GroupRow(
                row.title,
                place,
                tagged,
                detail = row.detail,
                onClick = row.onClick.takeIf { row.chevron },
                onLongClick = row.menu?.let { menu -> { onMenu(menu) } },
            ) {
                if (row.status != null) StatusPill(row.value, row.status, icon = row.status.glyph)
                else GroupValue(row.value, swatch = row.swatch, chevron = row.chevron, tone = row.tone)
            }
        is SettingsRow.Toggle -> {
            // The switch's knob stretches while its row is pressed, as Hanji's does under the finger.
            val press = remember { PressSource() }
            GroupRow(
                row.title,
                place,
                tagged,
                detail = row.detail,
                onClick = { row.onToggle(!row.on) },
                press = press,
            ) {
                GroupSwitch(row.on, press = press)
            }
        }
        is SettingsRow.Add -> GroupRow(row.title, place, tagged, onClick = row.onClick)
    }
}
