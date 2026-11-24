package codes.afk.velvet.feature.settings.subtitles.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.model.BoxDarkness
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.ui.ink
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleActions
import codes.afk.velvet.feature.settings.subtitles.label
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import kotlinx.collections.immutable.toImmutableList

/** What the colour and box darkness sheets are about, so tests can tell which is up. */
internal const val COLOR_SHEET = "subtitle-color"
internal const val DARKNESS_SHEET = "subtitle-box-darkness"

private val Defaults = SubtitleStyle()

/**
 * How the colour row raises its choices as the sheet: each colour as its swatch and name, "Default" beside White and
 * the tick on [selected]. Null where there is no sheet, and the row then leads nowhere.
 */
@Composable
internal fun rememberShowColors(selected: SubtitleColor, actions: SubtitleStyleActions): (() -> Unit)? {
    val sheet = LocalSheet.current ?: return null
    val texts = rememberSettingsTexts()
    val current = rememberUpdatedState(selected)
    return remember(sheet, actions, texts) {
        {
            val choices =
                SubtitleColor.entries
                    .map { color ->
                        SheetChoice(
                            texts.string(color.label),
                            onClick = { actions.onColor(color) },
                            tag = texts.defaultTag(color == Defaults.color),
                            selected = color == current.value,
                            swatch = color.ink,
                        )
                    }
                    .toImmutableList()
            sheet.show(
                SheetContent(
                    head = {
                        SheetTitle(
                            texts.string(R.string.subtitle_style_color),
                            line = texts.string(R.string.subtitle_style_color_explainer),
                        )
                    },
                    body = { SheetChoices(choices) },
                    tag = COLOR_SHEET,
                )
            )
        }
    }
}

/** The box darkness row's sheet: 40, 60 (the default) and 80 %, each with what it does to the picture. */
@Composable
internal fun rememberShowBoxDarkness(selected: BoxDarkness, actions: SubtitleStyleActions): (() -> Unit)? {
    val sheet = LocalSheet.current ?: return null
    val texts = rememberSettingsTexts()
    val current = rememberUpdatedState(selected)
    return remember(sheet, actions, texts) {
        {
            val choices =
                BoxDarkness.entries
                    .map { darkness ->
                        SheetChoice(
                            texts.percent(darkness.percent),
                            onClick = { actions.onBoxDarkness(darkness) },
                            meaning = darkness.meaning?.let(texts::string),
                            tag = texts.defaultTag(darkness == Defaults.boxDarkness),
                            selected = darkness == current.value,
                        )
                    }
                    .toImmutableList()
            sheet.show(
                SheetContent(
                    head = {
                        SheetTitle(
                            texts.string(R.string.subtitle_style_box_darkness),
                            line = texts.string(R.string.subtitle_style_box_darkness_explainer),
                        )
                    },
                    body = { SheetChoices(choices) },
                    tag = DARKNESS_SHEET,
                )
            )
        }
    }
}

private fun SettingsTexts.defaultTag(isDefault: Boolean): String? =
    if (isDefault) string(R.string.subtitle_style_default) else null

private fun SettingsTexts.percent(value: Int): String = string(R.string.subtitle_style_percent, value)

/** What a darkness does to the picture, where it is worth saying. */
private val BoxDarkness.meaning: Int?
    get() =
        when (this) {
            BoxDarkness.Light -> R.string.subtitle_style_box_light
            BoxDarkness.Medium -> null
            BoxDarkness.Dark -> R.string.subtitle_style_box_dark
        }
