package codes.afk.velvet.feature.settings.ui

import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.ui.fileSizeOf
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsUiState

/** "2 GB". */
internal fun StorageBufferSize.label(texts: SettingsTexts): String =
    texts.string(R.string.settings_storage_size, gigabytes)

/**
 * The storage buffer's rows, the same on both form factors: its size, which opens its choices, and Clear with what it
 * would free, offered only while no film plays and there is something to clear.
 */
internal fun storageRows(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
): List<SettingsRow> {
    val storage = state.storage
    val used = storage.usedBytes
    val canClear = !storage.inUse && used != null && used > 0
    return listOf(
        SettingsRow.Value(
            "storage-buffer",
            texts.string(R.string.settings_storage_buffer),
            null,
            state.playback.storageBuffer.label(texts),
            onClick = { open(Choice.StorageBuffer) },
            icon = RemixIcon.Download,
        ),
        SettingsRow.Value(
            "clear-storage",
            texts.string(R.string.settings_storage_clear),
            if (storage.inUse) texts.string(R.string.settings_storage_in_use) else null,
            when {
                used == null -> ""
                used > 0 -> fileSizeOf(used)?.let { "${it.value} ${it.unit}" }.orEmpty()
                else -> texts.string(R.string.settings_storage_empty)
            },
            chevron = canClear,
            onClick = actions::onClearStorage,
            icon = RemixIcon.Delete,
        ),
    )
}
