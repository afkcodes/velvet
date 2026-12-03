package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHead
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.ChoiceContent
import kotlinx.collections.immutable.toImmutableList

/** What every settings choice's sheet is about, so its tests can tell whether it is up. */
internal const val CHOICE_SHEET = "choice"

/**
 * How a settings choice is raised on the phone: as the app's one sheet, its title and what it does, then every option
 * with what it means, a tag where it has one ("Default") and the tick on the current one. Picking one calls its action
 * and lowers the sheet. Null where there is no sheet: the choice then opens its dialog.
 */
@Composable
internal fun rememberShowChoice(contentOf: (Choice) -> ChoiceContent): ((Choice) -> Unit)? {
    val sheet = LocalSheet.current ?: return null
    val current = rememberUpdatedState(contentOf)
    return remember(sheet) { { choice -> sheet.show(current.value(choice).onSheet()) } }
}

private fun ChoiceContent.onSheet(): SheetContent =
    if (options.all { it.icon != null }) {
        SheetContent(
            head = { SheetHead(title) },
            actions = options.map { SheetAction(checkNotNull(it.icon), it.label, it.onPick ?: {}) }.toImmutableList(),
            tag = CHOICE_SHEET,
        )
    } else {
        val choices =
            options
                .map {
                    SheetChoice(
                        it.label,
                        it.onPick,
                        meaning = it.detail,
                        tag = it.tag,
                        selected = it.selected,
                        mark = it.mark,
                    )
                }
                .toImmutableList()
        SheetContent(head = { SheetTitle(title, line = line) }, body = { SheetChoices(choices) }, tag = CHOICE_SHEET)
    }
