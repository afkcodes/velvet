package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.storageChoices
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.label
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** What the storage buffer's sheet is about, so its tests can tell whether it is up. */
internal const val STORAGE_SHEET = "storage"

/**
 * How "Buffer on storage" raises its sizes as the sheet, as Preferred quality does: its name and what it does, then 1,
 * 2 and 4 GB with what each keeps ahead, "Default" beside 2 GB and the tick on [selected]. Picking one calls
 * [SettingsActions.onStorageBuffer] and lowers the sheet. Null where there is no sheet: the row then opens its dialog.
 */
@Composable
internal fun rememberShowStorage(selected: StorageBufferSize, actions: SettingsActions): (() -> Unit)? {
    val sheet = LocalSheet.current ?: return null
    val texts = rememberSettingsTexts()
    val current = rememberUpdatedState(selected)
    return remember(sheet, actions, texts) {
        {
            val choices = storageSheetChoices(current.value, actions, texts)
            sheet.show(
                SheetContent(
                    head = {
                        SheetTitle(
                            texts.string(R.string.settings_storage_buffer),
                            line = texts.string(R.string.settings_storage_buffer_explainer),
                        )
                    },
                    body = { SheetChoices(choices) },
                    tag = STORAGE_SHEET,
                )
            )
        }
    }
}

private fun storageSheetChoices(
    selected: StorageBufferSize,
    actions: SettingsActions,
    texts: SettingsTexts,
): ImmutableList<SheetChoice> =
    storageChoices(selected)
        .map { choice ->
            SheetChoice(
                choice.size.label(texts),
                onClick = { actions.onStorageBuffer(choice.size) },
                meaning = texts.string(choice.meaning),
                tag = if (choice.isDefault) texts.string(R.string.settings_quality_default_tag) else null,
                selected = choice.isSelected,
            )
        }
        .toImmutableList()
