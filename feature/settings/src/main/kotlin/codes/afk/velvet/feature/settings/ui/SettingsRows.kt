package codes.afk.velvet.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.TvFocusStyle
import codes.afk.velvet.feature.settings.AddonRow
import codes.afk.velvet.feature.settings.AddonStatus
import codes.afk.velvet.feature.settings.LanguageTags
import codes.afk.velvet.feature.settings.Licences
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsUiState
import java.util.Locale

/** The groups of the list on the phone (one page) and the categories on TV (one pane each). */
internal enum class SettingsGroup {
    Addons,
    Playback,
    Subtitles,
    Appearance,
    About,
}

/** The dot before a status: green when all is well, amber when it is not. */
internal enum class Dot {
    Ok,
    Warn,
}

/** One row of a settings list, with what it says already worked out. */
internal sealed interface SettingsRow {
    val key: String

    /** A title with an optional line under it and a value at the right: opens a choice, or a page. */
    data class Value(
        override val key: String,
        val title: String,
        val detail: String?,
        val value: String,
        val tile: String? = null,
        val lightTile: Boolean = false,
        val dot: Dot? = null,
        val chevron: Boolean = true,
        val onClick: () -> Unit = {},
    ) : SettingsRow

    /** A title and a switch. */
    data class Toggle(
        override val key: String,
        val title: String,
        val detail: String?,
        val on: Boolean,
        val onToggle: (Boolean) -> Unit,
    ) : SettingsRow

    /** "Add an add-on", with a plus. */
    data class Add(override val key: String, val title: String, val onClick: () -> Unit) : SettingsRow
}

/** What a tap on a value row opens. */
internal sealed interface Choice {
    data object Quality : Choice

    data object AudioLanguage : Choice

    data object SubtitleLanguage : Choice

    data object SubtitleMode : Choice

    data object FocusStyle : Choice

    data object Licences : Choice

    data class Addon(val key: String) : Choice
}

/** One line of a choice: [onPick] null means it is only to be read (the licences). */
internal data class Option(val label: String, val detail: String?, val selected: Boolean, val onPick: (() -> Unit)?)

/** A choice as a dialog shows it. */
internal data class ChoiceContent(val title: String, val options: List<Option>)

@Composable
private fun PreferredQuality.label(): String =
    stringResource(
        when (this) {
            PreferredQuality.Best -> R.string.settings_quality_best
            PreferredQuality.Uhd -> R.string.settings_quality_uhd
            PreferredQuality.FullHd -> R.string.settings_quality_fhd
            PreferredQuality.Hd -> R.string.settings_quality_hd
        }
    )

@Composable
private fun SubtitleMode.label(): String =
    stringResource(
        if (this == SubtitleMode.Off) R.string.settings_subtitles_off else R.string.settings_subtitles_when_needed
    )

@Composable
private fun TvFocusStyle.label(): String =
    stringResource(
        when (this) {
            TvFocusStyle.Projector -> R.string.settings_focus_projector
            TvFocusStyle.Loupe -> R.string.settings_focus_loupe
            TvFocusStyle.Depth -> R.string.settings_focus_depth
        }
    )

/** The language's own name in the device's language ("English"), or "Device language" for none. */
@Composable
private fun String?.languageLabel(): String =
    if (this == null) stringResource(R.string.settings_device_language)
    else Locale.forLanguageTag(this).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.titlecase() }

@Composable
private fun List<ResourceKind>.offerLine(): String {
    val catalogs = ResourceKind.Catalog in this
    val details = ResourceKind.Meta in this
    val parts =
        listOfNotNull(
            when {
                catalogs && details -> stringResource(R.string.settings_offers_catalogs_details)
                catalogs -> stringResource(R.string.settings_offers_catalogs)
                details -> stringResource(R.string.settings_offers_details)
                else -> null
            },
            if (ResourceKind.Stream in this) stringResource(R.string.settings_offers_streams) else null,
            if (ResourceKind.Subtitles in this) stringResource(R.string.settings_offers_subtitles) else null,
        )
    return parts.joinToString(" · ").ifEmpty { stringResource(R.string.settings_offers_nothing) }
}

@Composable
private fun AddonRow.toRow(open: (Choice) -> Unit): SettingsRow {
    val (value, dot) =
        when (status) {
            AddonStatus.Ready ->
                if (isAiostreams) stringResource(R.string.settings_status_connected) to Dot.Ok
                else stringResource(R.string.settings_status_on) to null
            AddonStatus.NeedsSetup -> stringResource(R.string.settings_status_needs_setup) to Dot.Warn
            AddonStatus.NotAnswering -> stringResource(R.string.settings_status_not_answering) to Dot.Warn
        }
    return SettingsRow.Value(
        key = "addon/$key",
        title = name,
        detail = offers.offerLine(),
        value = value,
        tile = if (isAiostreams) "AI" else name.take(1).uppercase(),
        lightTile = isAiostreams,
        dot = dot,
        onClick = { open(Choice.Addon(key)) },
    )
}

/** The rows of [group] for what the viewer has chosen; [open] shows a choice, [onAddAddon] the setup screen. */
@Composable
internal fun rowsOf(
    group: SettingsGroup,
    state: SettingsUiState,
    actions: SettingsActions,
    open: (Choice) -> Unit,
): List<SettingsRow> {
    val playback = state.playback
    return when (group) {
        SettingsGroup.Addons ->
            state.addons.map { it.toRow(open) } +
                SettingsRow.Add("add", stringResource(R.string.settings_add_addon), actions::onAddAddon)
        SettingsGroup.Playback -> playbackRows(state, actions, open)
        SettingsGroup.Subtitles ->
            listOf(
                SettingsRow.Value(
                    "subtitles",
                    stringResource(R.string.settings_subtitles),
                    null,
                    playback.subtitles.label(),
                ) {
                    open(Choice.SubtitleMode)
                },
                SettingsRow.Value(
                    "subtitle-language",
                    stringResource(R.string.settings_subtitle_language),
                    null,
                    playback.subtitleLanguage.languageLabel(),
                ) {
                    open(Choice.SubtitleLanguage)
                },
            )
        SettingsGroup.Appearance ->
            listOf(
                SettingsRow.Value(
                    "focus-style",
                    stringResource(R.string.settings_focus_style),
                    null,
                    state.focusStyle.label(),
                ) {
                    open(Choice.FocusStyle)
                }
            )
        SettingsGroup.About ->
            listOf(
                SettingsRow.Value(
                    "version",
                    stringResource(R.string.settings_version),
                    null,
                    state.version,
                    chevron = false,
                ),
                SettingsRow.Value("licences", stringResource(R.string.settings_licences), null, "") {
                    open(Choice.Licences)
                },
            )
    }
}

@Composable
private fun playbackRows(state: SettingsUiState, actions: SettingsActions, open: (Choice) -> Unit): List<SettingsRow> {
    val playback = state.playback
    return listOf(
        SettingsRow.Value("quality", stringResource(R.string.settings_quality), null, playback.quality.label()) {
            open(Choice.Quality)
        },
        SettingsRow.Value(
            "audio-language",
            stringResource(R.string.settings_audio_language),
            null,
            playback.audioLanguage.languageLabel(),
        ) {
            open(Choice.AudioLanguage)
        },
        SettingsRow.Toggle(
            "frame-rate",
            stringResource(R.string.settings_frame_rate),
            stringResource(R.string.settings_frame_rate_detail),
            playback.matchFrameRate,
            actions::onMatchFrameRate,
        ),
        SettingsRow.Toggle(
            "resume",
            stringResource(R.string.settings_resume),
            null,
            playback.resume,
            actions::onResume,
        ),
    )
}

/** The dialog for [choice]: its options, the current one marked. [close] is called after one is picked. */
@Composable
internal fun Choice.content(state: SettingsUiState, actions: SettingsActions, close: () -> Unit): ChoiceContent {
    val playback = state.playback
    fun pick(action: () -> Unit): () -> Unit = {
        action()
        close()
    }
    return when (this) {
        Choice.Quality ->
            ChoiceContent(
                stringResource(R.string.settings_quality),
                PreferredQuality.entries.map {
                    Option(it.label(), null, it == playback.quality, pick { actions.onQuality(it) })
                },
            )
        Choice.AudioLanguage ->
            ChoiceContent(
                stringResource(R.string.settings_audio_language),
                languageOptions(playback.audioLanguage) { tag -> pick { actions.onAudioLanguage(tag) } },
            )
        Choice.SubtitleLanguage ->
            ChoiceContent(
                stringResource(R.string.settings_subtitle_language),
                languageOptions(playback.subtitleLanguage) { tag -> pick { actions.onSubtitleLanguage(tag) } },
            )
        Choice.SubtitleMode ->
            ChoiceContent(
                stringResource(R.string.settings_subtitles),
                SubtitleMode.entries.map {
                    Option(it.label(), null, it == playback.subtitles, pick { actions.onSubtitles(it) })
                },
            )
        Choice.FocusStyle ->
            ChoiceContent(
                stringResource(R.string.settings_focus_style),
                TvFocusStyle.entries.map {
                    Option(it.label(), null, it == state.focusStyle, pick { actions.onFocusStyle(it) })
                },
            )
        Choice.Licences ->
            ChoiceContent(
                stringResource(R.string.settings_licences),
                Licences.map { Option(it.library, it.licence, false, null) },
            )
        is Choice.Addon -> addonChoice(state, actions, close)
    }
}

@Composable
private fun languageOptions(current: String?, onPick: (String?) -> () -> Unit): List<Option> =
    (listOf<String?>(null) + LanguageTags).map { tag -> Option(tag.languageLabel(), null, tag == current, onPick(tag)) }

@Composable
private fun Choice.Addon.addonChoice(
    state: SettingsUiState,
    actions: SettingsActions,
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
                    stringResource(R.string.settings_addon_move_up),
                    null,
                    false,
                    run { actions.onMoveAddon(key, true) },
                )
            )
        }
        if (addon?.canMoveDown == true) {
            add(
                Option(
                    stringResource(R.string.settings_addon_move_down),
                    null,
                    false,
                    run { actions.onMoveAddon(key, false) },
                )
            )
        }
        add(Option(stringResource(R.string.settings_addon_remove), null, false, run { actions.onRemoveAddon(key) }))
    }
    return ChoiceContent(addon?.name.orEmpty(), options)
}
