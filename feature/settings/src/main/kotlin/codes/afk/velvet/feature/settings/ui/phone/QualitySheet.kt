package codes.afk.velvet.feature.settings.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.qualityChoices
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** What the quality sheet is about, so its tests can tell whether it is up. */
internal const val QUALITY_SHEET = "quality"

/**
 * How "Preferred quality" raises its choices as the sheet (the mock's `m-quality.html`): its name and what it does,
 * then every quality with what it means, "Default" beside Best available and the tick on [selected]. Picking one calls
 * [SettingsActions.onQuality] and lowers the sheet. Null where there is no sheet: the row then opens its dialog.
 */
@Composable
internal fun rememberShowQuality(selected: PreferredQuality, actions: SettingsActions): (() -> Unit)? {
    val sheet = LocalSheet.current ?: return null
    val texts = rememberSettingsTexts()
    val current = rememberUpdatedState(selected)
    return remember(sheet, actions, texts) {
        {
            val choices = qualitySheetChoices(current.value, actions, texts)
            sheet.show(
                SheetContent(
                    head = {
                        SheetTitle(
                            texts.string(R.string.settings_quality),
                            line = texts.string(R.string.settings_quality_explainer),
                        )
                    },
                    body = { SheetChoices(choices) },
                    tag = QUALITY_SHEET,
                )
            )
        }
    }
}

private fun qualitySheetChoices(
    selected: PreferredQuality,
    actions: SettingsActions,
    texts: SettingsTexts,
): ImmutableList<SheetChoice> =
    qualityChoices(selected)
        .map { choice ->
            SheetChoice(
                texts.string(choice.label),
                onClick = { actions.onQuality(choice.quality) },
                meaning = texts.string(choice.meaning),
                tag = if (choice.isDefault) texts.string(R.string.settings_quality_default_tag) else null,
                selected = choice.isSelected,
            )
        }
        .toImmutableList()
