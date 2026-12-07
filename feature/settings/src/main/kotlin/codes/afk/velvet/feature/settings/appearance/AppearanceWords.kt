package codes.afk.velvet.feature.settings.appearance

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.ui.accent
import codes.afk.velvet.feature.settings.R

/** A paper's name: Ink, Charcoal, Paper. */
@get:StringRes
internal val PaperChoice.title: Int
    get() =
        when (this) {
            PaperChoice.Ink -> R.string.appearance_ink
            PaperChoice.Charcoal -> R.string.appearance_charcoal
            PaperChoice.Paper -> R.string.appearance_paper_name
        }

/** What a paper's card says under its name: the phone's few words, or the TV mock's longer line. */
@StringRes
internal fun PaperChoice.detail(tv: Boolean): Int =
    when (this) {
        PaperChoice.Ink -> if (tv) R.string.appearance_ink_detail_tv else R.string.appearance_ink_detail
        PaperChoice.Charcoal -> if (tv) R.string.appearance_charcoal_detail_tv else R.string.appearance_charcoal_detail
        PaperChoice.Paper -> if (tv) R.string.appearance_paper_detail_tv else R.string.appearance_paper_detail
    }

/** The note under the papers on the phone: what the chosen one is for, and that art stays dark on every paper. */
@get:StringRes
internal val PaperChoice.note: Int
    get() =
        when (this) {
            PaperChoice.Ink -> R.string.appearance_ink_note
            PaperChoice.Charcoal -> R.string.appearance_charcoal_note
            PaperChoice.Paper -> R.string.appearance_paper_note
        }

/** An accent's name, as its swatch says it. */
@get:StringRes
internal val AccentChoice.title: Int
    get() =
        when (this) {
            AccentChoice.Scarlet -> R.string.appearance_scarlet
            AccentChoice.Rose -> R.string.appearance_rose
            AccentChoice.Ember -> R.string.appearance_ember
            AccentChoice.Amber -> R.string.appearance_amber
            AccentChoice.Lime -> R.string.appearance_lime
            AccentChoice.Moss -> R.string.appearance_moss
            AccentChoice.Teal -> R.string.appearance_teal
            AccentChoice.Azure -> R.string.appearance_azure
            AccentChoice.Cobalt -> R.string.appearance_cobalt
            AccentChoice.Iris -> R.string.appearance_iris
            AccentChoice.Violet -> R.string.appearance_violet
            AccentChoice.Mono -> R.string.appearance_mono
        }

/** Every accent's name, read once for the device's language. */
@Composable
internal fun rememberAccentNames(): Map<AccentChoice, String> {
    val resources = LocalResources.current
    return remember(resources) { AccentChoice.entries.associateWith { resources.getString(it.title) } }
}

/** The viewer's choice for the design system's accent the picker gives back. */
internal val Accent.choice: AccentChoice
    get() = AccentChoice.entries.first { it.accent == this }
