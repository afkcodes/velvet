package codes.afk.velvet.feature.settings.ui

import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsUiState

/** "Cast and crew": whether the cast's photos and pages are on, which a TMDB token of the viewer's turns on. */
internal fun castKeyRow(
    state: SettingsUiState,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
    icon: VelvetGlyph? = null,
): SettingsRow =
    SettingsRow.Value(
        "cast-key",
        texts.string(R.string.cast_key_title),
        texts.string(if (state.castKey.hasKey) R.string.cast_key_row_on else R.string.cast_key_row_off),
        texts.string(if (state.castKey.hasKey) R.string.settings_status_on else R.string.settings_status_off),
        icon = icon,
        onClick = { open(Choice.CastKey) },
    )
