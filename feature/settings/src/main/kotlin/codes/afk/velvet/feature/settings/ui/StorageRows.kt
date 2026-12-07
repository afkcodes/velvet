package codes.afk.velvet.feature.settings.ui

import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.ui.fileSizeOf
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsUiState

/** "2 GB". */
internal fun StorageBufferSize.label(texts: SettingsTexts): String =
    texts.string(R.string.settings_storage_size, gigabytes)

/** "Automatic" or "Off". */
internal fun ParallelDownloading.label(texts: SettingsTexts): String =
    texts.string(
        when (this) {
            ParallelDownloading.Automatic -> R.string.settings_parallel_automatic
            ParallelDownloading.Off -> R.string.settings_parallel_off
        }
    )

private fun ParallelDownloading.meaning(texts: SettingsTexts): String =
    texts.string(
        when (this) {
            ParallelDownloading.Automatic -> R.string.settings_parallel_automatic_meaning
            ParallelDownloading.Off -> R.string.settings_parallel_off_meaning
        }
    )

/**
 * The storage buffer's rows, the same on both form factors: its size, which opens its choices; Clear with what it would
 * free, offered only while no film plays and there is something to clear; and Parallel downloading, how it downloads.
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
            icon = VelvetGlyph.Download,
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
            icon = VelvetGlyph.Delete,
        ),
        SettingsRow.Value(
            "parallel-downloading",
            texts.string(R.string.settings_parallel),
            null,
            state.playback.parallelDownloading.label(texts),
            onClick = { open(Choice.ParallelDownloading) },
            icon = VelvetGlyph.Link,
        ),
    )
}

/** Parallel downloading's choices, each with what it means, the current one marked; [pick] closes after one. */
internal fun parallelChoice(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    pick: (() -> Unit) -> () -> Unit,
): ChoiceContent =
    ChoiceContent(
        texts.string(R.string.settings_parallel),
        ParallelDownloading.entries.map {
            Option(
                it.label(texts),
                it.meaning(texts),
                it == state.playback.parallelDownloading,
                pick { actions.onParallelDownloading(it) },
            )
        },
    )
