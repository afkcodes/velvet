package codes.afk.velvet.feature.settings.ui

import androidx.compose.runtime.Composable
import codes.afk.velvet.core.designsystem.icon.TmdbLogo
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.TvFocusStyle
import codes.afk.velvet.feature.settings.LanguageTags
import codes.afk.velvet.feature.settings.Licences
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.qualityChoices
import codes.afk.velvet.feature.settings.storageChoices

/** The content of this choice: its options, the current one marked. [close] is called after one is picked. */
internal fun Choice.content(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    close: () -> Unit,
): ChoiceContent {
    val playback = state.playback
    fun pick(action: () -> Unit): () -> Unit = {
        action()
        close()
    }
    return when (this) {
        Choice.AudioLanguage,
        Choice.SubtitleLanguage,
        Choice.SubtitleMode,
        Choice.StepDown -> playbackChoice(state, actions, texts, ::pick)
        Choice.FocusStyle ->
            ChoiceContent(
                texts.string(R.string.settings_focus_style),
                TvFocusStyle.entries.map {
                    Option(it.label(texts), null, it == state.focusStyle, pick { actions.onFocusStyle(it) })
                },
            )
        Choice.Quality -> qualityContent(playback.quality, actions, texts, ::pick)
        Choice.StorageBuffer -> storageContent(playback.storageBuffer, actions, texts, ::pick)
        Choice.ParallelDownloading -> parallelChoice(state, actions, texts, ::pick)
        Choice.CastKey -> ChoiceContent(texts.string(R.string.cast_key_title), emptyList())
        Choice.Licences -> licencesContent(texts)
        is Choice.Addon -> addonChoice(state, actions, texts, close)
    }
}

/** The licences and notices, to be read; TMDB's carries its logo, as its terms ask. */
private fun licencesContent(texts: SettingsTexts) =
    ChoiceContent(
        texts.string(R.string.settings_licences),
        Licences.map {
            val mark: (@Composable () -> Unit)? = if (it.isTmdb) ({ TmdbLogo() }) else null
            Option(it.library, it.licence, false, null, mark = mark)
        },
    )

private fun qualityContent(
    selected: PreferredQuality,
    actions: SettingsActions,
    texts: SettingsTexts,
    pick: (() -> Unit) -> () -> Unit,
) =
    ChoiceContent(
        texts.string(R.string.settings_quality),
        qualityChoices(selected).map {
            Option(
                texts.string(it.label),
                texts.string(it.meaning),
                it.isSelected,
                pick { actions.onQuality(it.quality) },
                tag = if (it.isDefault) texts.string(R.string.settings_quality_default_tag) else null,
            )
        },
        line = texts.string(R.string.settings_quality_explainer),
    )

private fun storageContent(
    selected: StorageBufferSize,
    actions: SettingsActions,
    texts: SettingsTexts,
    pick: (() -> Unit) -> () -> Unit,
) =
    ChoiceContent(
        texts.string(R.string.settings_storage_buffer),
        storageChoices(selected).map {
            Option(
                it.size.label(texts),
                texts.string(it.meaning),
                it.isSelected,
                pick { actions.onStorageBuffer(it.size) },
                tag = if (it.isDefault) texts.string(R.string.settings_quality_default_tag) else null,
            )
        },
        line = texts.string(R.string.settings_storage_buffer_explainer),
    )

private fun languageOptions(texts: SettingsTexts, current: String?, onPick: (String?) -> () -> Unit): List<Option> =
    (listOf<String?>(null) + LanguageTags).map { tag ->
        Option(tag.languageLabel(texts), null, tag == current, onPick(tag))
    }

private fun Choice.Addon.addonChoice(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    close: () -> Unit,
): ChoiceContent {
    val addon = state.addons.firstOrNull { it.key == key }
    fun run(action: () -> Unit): () -> Unit = {
        action()
        close()
    }
    val options = buildList {
        if (addon?.canMoveUp == true) {
            add(
                Option(
                    texts.string(R.string.settings_addon_move_up),
                    null,
                    false,
                    run { actions.onMoveAddon(key, true) },
                    icon = VelvetGlyph.ArrowUp,
                )
            )
        }
        if (addon?.canMoveDown == true) {
            add(
                Option(
                    texts.string(R.string.settings_addon_move_down),
                    null,
                    false,
                    run { actions.onMoveAddon(key, false) },
                    icon = VelvetGlyph.ArrowDown,
                )
            )
        }
        add(
            Option(
                texts.string(R.string.settings_addon_remove),
                null,
                false,
                run { actions.onRemoveAddon(key) },
                icon = VelvetGlyph.Delete,
            )
        )
    }
    return ChoiceContent(addon?.name.orEmpty(), options)
}

/** The choices of the playback rows: the languages, when subtitles show and the step down. */
private fun Choice.playbackChoice(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    pick: (() -> Unit) -> () -> Unit,
): ChoiceContent {
    val playback = state.playback
    return when (this) {
        Choice.AudioLanguage ->
            ChoiceContent(
                texts.string(R.string.settings_audio_language),
                languageOptions(texts, playback.audioLanguage) { tag -> pick { actions.onAudioLanguage(tag) } },
            )
        Choice.SubtitleLanguage ->
            ChoiceContent(
                texts.string(R.string.settings_subtitle_language),
                languageOptions(texts, playback.subtitleLanguage) { tag -> pick { actions.onSubtitleLanguage(tag) } },
            )
        Choice.SubtitleMode ->
            ChoiceContent(
                texts.string(R.string.settings_subtitles),
                SubtitleMode.entries.map {
                    Option(it.label(texts), null, it == playback.subtitles, pick { actions.onSubtitles(it) })
                },
            )
        Choice.StepDown ->
            ChoiceContent(
                texts.string(R.string.settings_step_down),
                StepDownMode.entries.map {
                    Option(it.label(texts), it.meaning(texts), it == playback.stepDown, pick { actions.onStepDown(it) })
                },
            )
        else -> ChoiceContent("", emptyList())
    }
}
