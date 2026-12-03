package codes.afk.velvet.feature.settings.ui.phone

import androidx.annotation.StringRes
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.feature.settings.AddonRow
import codes.afk.velvet.feature.settings.AddonStatus
import codes.afk.velvet.feature.settings.PlaybackSwitch
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.SettingsActions
import codes.afk.velvet.feature.settings.SettingsUiState
import codes.afk.velvet.feature.settings.subtitles.label
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.Dot
import codes.afk.velvet.feature.settings.ui.SettingsRow
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.castKeyRow
import codes.afk.velvet.feature.settings.ui.label
import codes.afk.velvet.feature.settings.ui.languageLabel
import codes.afk.velvet.feature.settings.ui.offerLine
import codes.afk.velvet.feature.settings.ui.stepDownRow
import codes.afk.velvet.feature.settings.ui.storageRows

/** The groups of the phone's page, as `settings.html` has them. */
internal enum class PhoneGroup(@StringRes val title: Int) {
    Addons(R.string.settings_group_addons),
    Playback(R.string.settings_group_playback),
    Subtitles(R.string.settings_group_subtitles),
    About(R.string.settings_group_about),
}

/**
 * The rows of [group] on the phone, each with its glyph: an add-on's says what it is for (streams, catalogs,
 * subtitles), the others what they set. A tap on a value calls [open] with its choice; an add-on's row also holds its
 * order and removal for a long press.
 */
internal fun phoneRowsOf(
    group: PhoneGroup,
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
): List<SettingsRow> =
    when (group) {
        PhoneGroup.Addons ->
            state.addons.map { it.toPhoneRow(texts, open) } +
                SettingsRow.Value(
                    "add",
                    texts.string(R.string.settings_add_addon),
                    null,
                    "",
                    onClick = actions::onAddAddon,
                    icon = RemixIcon.Plus,
                ) +
                castKeyRow(state, texts, open, RemixIcon.Cast)
        PhoneGroup.Playback -> playbackRows(state, actions, texts, open)
        PhoneGroup.Subtitles -> subtitleRows(state, actions, texts, open)
        PhoneGroup.About -> aboutRows(state, texts, open) + listOfNotNull(backupRow(actions, texts))
    }

/** Ready is "Connected" for every add-on that answered, as the mock says it, with the green dot. */
private fun AddonRow.toPhoneRow(texts: SettingsTexts, open: (Choice) -> Unit): SettingsRow {
    val (value, dot) =
        when (status) {
            AddonStatus.Ready -> texts.string(R.string.settings_status_connected) to Dot.Ok
            AddonStatus.NeedsSetup -> texts.string(R.string.settings_status_needs_setup) to Dot.Warn
            AddonStatus.NotAnswering -> texts.string(R.string.settings_status_not_answering) to Dot.Warn
            AddonStatus.Off -> texts.string(R.string.settings_status_off) to null
        }
    val offered = offers.offerLine(texts)
    return SettingsRow.Value(
        key = "addon/$key",
        title = name,
        detail = if (isAiostreams) texts.string(R.string.settings_offers_home_server, offered) else offered,
        value = value,
        dot = dot,
        onClick = { open(Choice.Addon(key)) },
        icon = addonIcon(offers),
        menu = Choice.Addon(key),
    )
}

/** What an add-on is for, as a glyph: streams, else catalogs and details, else subtitles. */
private fun addonIcon(offers: List<ResourceKind>): RemixIcon =
    when {
        ResourceKind.Stream in offers -> RemixIcon.Addons
        ResourceKind.Catalog in offers || ResourceKind.Meta in offers -> RemixIcon.Movies
        ResourceKind.Subtitles in offers -> RemixIcon.Captions
        else -> RemixIcon.Addons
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
            icon = RemixIcon.Hd,
        ),
        SettingsRow.Value(
            "audio-language",
            texts.string(R.string.settings_audio_language),
            null,
            playback.audioLanguage.languageLabel(texts),
            onClick = { open(Choice.AudioLanguage) },
            icon = RemixIcon.Audio,
        ),
    ) +
        playbackSwitchRows(playback, actions, texts) +
        stepDownRow(playback, texts, open, RemixIcon.Layers) +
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
            icon = RemixIcon.Clock,
        ),
        SettingsRow.Toggle(
            "frame-rate",
            texts.string(R.string.settings_frame_rate),
            texts.string(R.string.settings_frame_rate_detail),
            playback.matchFrameRate,
            { actions.onPlaybackSwitch(PlaybackSwitch.MatchFrameRate, it) },
            icon = RemixIcon.Speed,
        ),
        SettingsRow.Toggle(
            "intro-timings",
            texts.string(R.string.settings_intro_timings),
            texts.string(R.string.settings_intro_timings_detail),
            playback.findIntroTimings,
            { actions.onPlaybackSwitch(PlaybackSwitch.FindIntroTimings, it) },
            icon = RemixIcon.Timer,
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
            icon = RemixIcon.Captions,
        ),
        SettingsRow.Value(
            "subtitle-language",
            texts.string(R.string.settings_subtitle_language),
            null,
            state.playback.subtitleLanguage.languageLabel(texts),
            onClick = { open(Choice.SubtitleLanguage) },
            icon = RemixIcon.Language,
        ),
        actions.onOpenSubtitleStyle?.let { openStyle ->
            SettingsRow.Value(
                "subtitle-style",
                texts.string(R.string.settings_subtitle_style),
                null,
                styleSummary(state, texts),
                onClick = openStyle,
                icon = RemixIcon.Palette,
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

/** Backup, where the app has its page: one locked file of the add-ons, the settings and what was watched. */
private fun backupRow(actions: SettingsActions, texts: SettingsTexts): SettingsRow? =
    actions.onOpenBackup?.let { openBackup ->
        SettingsRow.Value(
            "backup",
            texts.string(R.string.settings_backup),
            null,
            "",
            onClick = openBackup,
            icon = RemixIcon.Archive,
        )
    }

private fun aboutRows(state: SettingsUiState, texts: SettingsTexts, open: (Choice) -> Unit): List<SettingsRow> =
    listOf(
        SettingsRow.Value(
            "version",
            texts.string(R.string.settings_version),
            null,
            state.version,
            chevron = false,
            icon = RemixIcon.Info,
        ),
        SettingsRow.Value(
            "licences",
            texts.string(R.string.settings_licences),
            null,
            "",
            onClick = { open(Choice.Licences) },
            icon = RemixIcon.Shield,
        ),
    )
