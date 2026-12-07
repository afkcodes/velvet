package codes.afk.velvet.feature.settings.ui.phone

import androidx.annotation.StringRes
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.ui.accent
import codes.afk.velvet.core.ui.paper
import codes.afk.velvet.feature.settings.AddonRow
import codes.afk.velvet.feature.settings.AddonStatus
import codes.afk.velvet.feature.settings.PlaybackSwitch
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.appearance.title
import codes.afk.velvet.feature.settings.cast.CastKeyUi
import codes.afk.velvet.feature.settings.subtitles.label
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.backupRow
import codes.afk.velvet.feature.settings.ui.castKeyRow
import codes.afk.velvet.feature.settings.ui.label
import codes.afk.velvet.feature.settings.ui.languageLabel
import codes.afk.velvet.feature.settings.ui.stepDownRow
import codes.afk.velvet.feature.settings.ui.storageRows
import kotlinx.collections.immutable.persistentListOf

/** The groups of the phone's page. */
internal enum class PhoneGroup(@StringRes val title: Int) {
    Addons(R.string.settings_group_addons),
    Playback(R.string.settings_group_playback),
    Subtitles(R.string.settings_group_subtitles),
    Appearance(R.string.settings_group_appearance),
    About(R.string.settings_group_about),
}

/**
 * The rows of [group] on the phone, each saying what it sets. A tap on a value calls [open] with its choice. The
 * add-ons are one row that opens their page, its value what they say together (`summary`); Appearance is one row that
 * opens its page, its value the paper and the accent with the accent's swatch.
 */
internal fun phoneRowsOf(
    group: PhoneGroup,
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
): List<SettingsRow> =
    when (group) {
        PhoneGroup.Addons -> listOfNotNull(addonsRow(state, actions, texts)) + castKeyRow(state, texts, open)
        PhoneGroup.Playback -> playbackRows(state, actions, texts, open)
        PhoneGroup.Subtitles -> subtitleRows(state, actions, texts, open)
        PhoneGroup.Appearance -> listOfNotNull(appearanceRow(state, actions, texts))
        PhoneGroup.About -> aboutRows(state, texts, open) + listOfNotNull(backupRow(actions, texts))
    }

/** "Add-ons", with their glyph and what they say together: the row that opens the Add-ons page, where there is one. */
private fun addonsRow(state: SettingsUiState, actions: SettingsActions, texts: SettingsTexts): SettingsRow? =
    actions.onOpenAddons?.let { openAddons ->
        val (value, tone) = state.addons.summary(texts)
        SettingsRow.Value(
            "addons",
            texts.string(R.string.settings_group_addons),
            null,
            value,
            tone = tone,
            icon = VelvetGlyph.Addons,
            onClick = openAddons,
        )
    }

/**
 * What the add-ons say together, on Settings' Add-ons row: what needs attention first, in amber ("1 not answering",
 * then "2 need setup"); else how many are connected ("3 connected"), "All off" when the viewer switched every one off,
 * and "None yet" before the first. The second is the status whose ink the words take; null keeps the row's own.
 */
internal fun List<AddonRow>.summary(texts: SettingsTexts): Pair<String, Status?> {
    val notAnswering = count { it.status == AddonStatus.NotAnswering }
    val needsSetup = count { it.status == AddonStatus.NeedsSetup }
    val connected = count { it.status == AddonStatus.Ready }
    return when {
        isEmpty() -> texts.string(R.string.settings_addons_none) to null
        notAnswering > 0 -> texts.count(R.plurals.settings_addons_not_answering, notAnswering) to Status.Warning
        needsSetup > 0 -> texts.count(R.plurals.settings_addons_needs_setup, needsSetup) to Status.Warning
        connected == 0 -> texts.string(R.string.settings_addons_all_off) to null
        else -> texts.count(R.plurals.settings_addons_connected, connected) to null
    }
}

private fun playbackRows(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
): List<SettingsRow> {
    val playback = state.playback
    return listOf(
        SettingsRow.Value(
            "quality",
            texts.string(R.string.settings_quality),
            null,
            playback.quality.label(texts),
            onClick = { open(Choice.Quality) },
        ),
        SettingsRow.Value(
            "audio-language",
            texts.string(R.string.settings_audio_language),
            null,
            playback.audioLanguage.languageLabel(texts),
            onClick = { open(Choice.AudioLanguage) },
        ),
    ) +
        playbackSwitchRows(playback, actions, texts) +
        stepDownRow(playback, texts, open) +
        storageRows(state, actions, texts, open)
}

private fun playbackSwitchRows(
    playback: PlaybackPreferences,
    actions: SettingsActions,
    texts: SettingsTexts,
): List<SettingsRow> =
    listOf(
        SettingsRow.Toggle(
            "ask-before-resuming",
            texts.string(R.string.settings_ask_before_resuming),
            null,
            playback.askBeforeResuming,
            { actions.onPlaybackSwitch(PlaybackSwitch.AskBeforeResuming, it) },
        ),
        SettingsRow.Toggle(
            "frame-rate",
            texts.string(R.string.settings_frame_rate),
            texts.string(R.string.settings_frame_rate_detail),
            playback.matchFrameRate,
            { actions.onPlaybackSwitch(PlaybackSwitch.MatchFrameRate, it) },
        ),
        SettingsRow.Toggle(
            "intro-timings",
            texts.string(R.string.settings_intro_timings),
            texts.string(R.string.settings_intro_timings_detail),
            playback.findIntroTimings,
            { actions.onPlaybackSwitch(PlaybackSwitch.FindIntroTimings, it) },
        ),
    )

private fun subtitleRows(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
): List<SettingsRow> =
    listOfNotNull(
        SettingsRow.Value(
            "subtitles",
            texts.string(R.string.settings_subtitles),
            null,
            state.playback.subtitles.label(texts),
            onClick = { open(Choice.SubtitleMode) },
        ),
        SettingsRow.Value(
            "subtitle-language",
            texts.string(R.string.settings_subtitle_language),
            null,
            state.playback.subtitleLanguage.languageLabel(texts),
            onClick = { open(Choice.SubtitleLanguage) },
        ),
        actions.onOpenSubtitleStyle?.let { openStyle ->
            SettingsRow.Value(
                "subtitle-style",
                texts.string(R.string.settings_subtitle_style),
                null,
                styleSummary(state, texts),
                onClick = openStyle,
            )
        },
    )

/** "Large · White": the style's size and colour, what most viewers change. */
private fun styleSummary(state: SettingsUiState, texts: SettingsTexts): String =
    texts.string(
        R.string.settings_subtitle_style_value,
        texts.string(state.subtitleStyle.size.label),
        texts.string(state.subtitleStyle.color.label),
    )

/** "Ink · Scarlet", with the accent's swatch: the row that opens the Appearance page, where the app has one. */
private fun appearanceRow(state: SettingsUiState, actions: SettingsActions, texts: SettingsTexts): SettingsRow? =
    actions.onOpenAppearance?.let { openAppearance ->
        val appearance = state.appearance
        SettingsRow.Value(
            "appearance",
            texts.string(R.string.settings_paper_and_accent),
            null,
            texts.string(
                R.string.settings_appearance_value,
                texts.string(appearance.paper.title),
                texts.string(appearance.accent.title),
            ),
            swatch = VelvetColorScheme.of(appearance.paper.paper, appearance.accent.accent).accent,
            onClick = openAppearance,
        )
    }

private fun aboutRows(state: SettingsUiState, texts: SettingsTexts, open: (Choice) -> Unit): List<SettingsRow> =
    listOf(
        SettingsRow.Value("version", texts.string(R.string.settings_version), null, state.version, chevron = false),
        SettingsRow.Value(
            "licences",
            texts.string(R.string.settings_licences),
            null,
            "",
            onClick = { open(Choice.Licences) },
        ),
    )

/**
 * This state without what changes as the add-ons are asked again, which the page does as it opens. Every group but the
 * add-ons' is made from it, so only that group is made again then.
 */
internal fun SettingsUiState.withoutAddons(): SettingsUiState =
    copy(addons = persistentListOf(), isRefreshing = false, castKey = CastKeyUi(), problem = null)
