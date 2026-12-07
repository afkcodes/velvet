package codes.afk.velvet.feature.settings.ui

import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions

/**
 * Backup, last in About on both form factors, where the app has its page: one locked file of the add-ons, the settings
 * and what was watched.
 */
internal fun backupRow(actions: SettingsActions, texts: SettingsTexts): SettingsRow? =
    actions.onOpenBackup?.let { openBackup ->
        SettingsRow.Value(
            "backup",
            texts.string(R.string.settings_backup),
            null,
            "",
            onClick = openBackup,
            icon = VelvetGlyph.Archive,
        )
    }
