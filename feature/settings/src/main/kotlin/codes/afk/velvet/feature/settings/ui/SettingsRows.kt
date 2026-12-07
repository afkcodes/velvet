package codes.afk.velvet.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.feature.settings.AddonRow
import codes.afk.velvet.feature.settings.AddonStatus
import codes.afk.velvet.feature.settings.Licences
import codes.afk.velvet.feature.settings.PlaybackSwitch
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

/** One row of a settings list, with what it says already worked out. */
@Immutable
internal sealed interface SettingsRow {
    val key: String

    /**
     * A title with an optional line under it and a value at the right: opens a choice, or a page. A [status] says the
     * value as a status pill (an add-on connected, or in need of setup); a [tone] sets the value's words in a status's
     * ink instead, beside the chevron (the phone's Add-ons row: "1 not answering"); a [swatch] stands before the value
     * (the accent). An [icon] stands before the title (the phone's Add-ons row).
     */
    data class Value(
        override val key: String,
        val title: String,
        val detail: String?,
        val value: String,
        val status: Status? = null,
        val swatch: Color? = null,
        val chevron: Boolean = true,
        /** What holding the row opens on the phone (an add-on's order and removal), if anything. */
        val menu: Choice? = null,
        val tone: Status? = null,
        val icon: VelvetGlyph? = null,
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

/** A row's kind, so a lazy list reuses a row's composition only for one of the same kind. */
internal val SettingsRow.contentType: Int
    get() =
        when (this) {
            is SettingsRow.Value -> 0
            is SettingsRow.Toggle -> 1
            is SettingsRow.Add -> 2
        }

/** The glyph a row's status pill carries: a tick for connected, an hourglass for waiting, the sign for a warning. */
internal val Status.glyph: VelvetGlyph
    get() =
        when (this) {
            Status.Ready -> VelvetGlyph.Check
            Status.Waiting -> VelvetGlyph.Hourglass
            Status.Warning -> VelvetGlyph.Warning
        }

/**
 * What an add-on's row says of it: "Connected" (green) for the AIOStreams add-on that answered, or for every one that
 * did when [connectedForAll] (the phone says so of each); "Needs setup" and "Not answering" in amber; "On" and "Off"
 * plainly.
 */
internal fun AddonRow.statusValue(texts: SettingsTexts, connectedForAll: Boolean): Pair<String, Status?> =
    when (status) {
        AddonStatus.Ready ->
            if (isAiostreams || connectedForAll) texts.string(R.string.settings_status_connected) to Status.Ready
            else texts.string(R.string.settings_status_on) to null
        AddonStatus.NeedsSetup -> texts.string(R.string.settings_status_needs_setup) to Status.Warning
        AddonStatus.NotAnswering -> texts.string(R.string.settings_status_not_answering) to Status.Warning
        AddonStatus.Off -> texts.string(R.string.settings_status_off) to null
    }

/** What a tap on a value row opens. */
@Immutable
internal sealed interface Choice {
    data object Quality : Choice

    data object AudioLanguage : Choice

    data object SubtitleLanguage : Choice

    data object SubtitleMode : Choice

    /** "When the connection can't keep up": switch automatically, ask, or never. */
    data object StepDown : Choice

    data object StorageBuffer : Choice

    data object ParallelDownloading : Choice

    /** "Cast and crew": the TMDB token, which has a sheet (the TV's dialog) of its own. */
    data object CastKey : Choice

    data object Licences : Choice

    data class Addon(val key: String) : Choice
}

/**
 * One line of a choice: [onPick] null means it is only to be read (the licences). [tag] is a word beside the label
 * ("Default"), which the phone's sheet shows. An [icon] makes it something to do rather than a choice (an add-on's Move
 * up, Remove): the phone shows such options as the action sheet's rows.
 */
@Immutable
internal data class Option(
    val label: String,
    val detail: String?,
    val selected: Boolean,
    val onPick: (() -> Unit)?,
    val tag: String? = null,
    val icon: VelvetGlyph? = null,
    /** A service's own logo under its notice. */
    val mark: (@Composable () -> Unit)? = null,
)

/**
 * A choice as the phone's sheet or TV's dialog shows it: its [title], what it does under it ([line], on the sheet) and
 * its [options].
 */
@Immutable internal data class ChoiceContent(val title: String, val options: List<Option>, val line: String? = null)

internal fun PreferredQuality.label(texts: SettingsTexts): String =
    texts.string(
        when (this) {
            PreferredQuality.Best -> R.string.settings_quality_best
            PreferredQuality.Uhd -> R.string.settings_quality_uhd
            PreferredQuality.FullHd -> R.string.settings_quality_fhd
            PreferredQuality.Hd -> R.string.settings_quality_hd
        }
    )

internal fun SubtitleMode.label(texts: SettingsTexts): String =
    texts.string(
        if (this == SubtitleMode.Off) R.string.settings_subtitles_off else R.string.settings_subtitles_when_needed
    )

/** The language's own name in the device's language ("English"), or "Device language" for none. */
internal fun String?.languageLabel(texts: SettingsTexts): String =
    if (this == null) texts.string(R.string.settings_device_language)
    else Locale.forLanguageTag(this).getDisplayLanguage(Locale.getDefault()).replaceFirstChar { it.titlecase() }

internal fun List<ResourceKind>.offerLine(texts: SettingsTexts): String {
    val catalogs = ResourceKind.Catalog in this
    val details = ResourceKind.Meta in this
    val parts =
        listOfNotNull(
            when {
                catalogs && details -> texts.string(R.string.settings_offers_catalogs_details)
                catalogs -> texts.string(R.string.settings_offers_catalogs)
                details -> texts.string(R.string.settings_offers_details)
                else -> null
            },
            if (ResourceKind.Stream in this) texts.string(R.string.settings_offers_streams) else null,
            if (ResourceKind.Subtitles in this) texts.string(R.string.settings_offers_subtitles) else null,
        )
    return parts.joinToString(" · ").ifEmpty { texts.string(R.string.settings_offers_nothing) }
}

private fun AddonRow.toRow(texts: SettingsTexts, open: (Choice) -> Unit): SettingsRow {
    val (value, status) = statusValue(texts, connectedForAll = false)
    return SettingsRow.Value(
        key = "addon/$key",
        title = name,
        detail = offers.offerLine(texts),
        value = value,
        status = status,
        onClick = { open(Choice.Addon(key)) },
    )
}

/** The rows of [group] for what the viewer has chosen; [open] shows a choice. */
internal fun rowsOf(
    group: SettingsGroup,
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
): List<SettingsRow> =
    when (group) {
        SettingsGroup.Addons ->
            state.addons.map { it.toRow(texts, open) } +
                SettingsRow.Add("add", texts.string(R.string.settings_add_addon), actions::onAddAddon) +
                castKeyRow(state, texts, open)
        SettingsGroup.Playback -> playbackRows(state, actions, texts, open)
        SettingsGroup.Subtitles -> subtitleRows(state, texts, open)
        SettingsGroup.Appearance -> emptyList()
        SettingsGroup.About -> aboutRows(state, texts, open) + listOfNotNull(backupRow(actions, texts))
    }

private fun subtitleRows(state: SettingsUiState, texts: SettingsTexts, open: (Choice) -> Unit): List<SettingsRow> =
    listOf(
        SettingsRow.Value(
            "subtitles",
            texts.string(R.string.settings_subtitles),
            null,
            state.playback.subtitles.label(texts),
        ) {
            open(Choice.SubtitleMode)
        },
        SettingsRow.Value(
            "subtitle-language",
            texts.string(R.string.settings_subtitle_language),
            null,
            state.playback.subtitleLanguage.languageLabel(texts),
        ) {
            open(Choice.SubtitleLanguage)
        },
    )

private fun aboutRows(state: SettingsUiState, texts: SettingsTexts, open: (Choice) -> Unit): List<SettingsRow> =
    listOf(
        SettingsRow.Value(
            "version",
            texts.string(R.string.settings_version),
            null,
            state.version,
            chevron = false,
        ),
        SettingsRow.Value("licences", texts.string(R.string.settings_licences), null, "") {
            open(Choice.Licences)
        },
    )

private fun playbackRows(
    state: SettingsUiState,
    actions: SettingsActions,
    texts: SettingsTexts,
    open: (Choice) -> Unit,
): List<SettingsRow> {
    val playback = state.playback
    return listOf(
        SettingsRow.Value("quality", texts.string(R.string.settings_quality), null, playback.quality.label(texts)) {
            open(Choice.Quality)
        },
        SettingsRow.Value(
            "audio-language",
            texts.string(R.string.settings_audio_language),
            null,
            playback.audioLanguage.languageLabel(texts),
        ) {
            open(Choice.AudioLanguage)
        },
        SettingsRow.Toggle(
            "frame-rate",
            texts.string(R.string.settings_frame_rate),
            texts.string(R.string.settings_frame_rate_detail),
            playback.matchFrameRate,
            { actions.onPlaybackSwitch(PlaybackSwitch.MatchFrameRate, it) },
        ),
        SettingsRow.Toggle(
            "ask-before-resuming",
            texts.string(R.string.settings_ask_before_resuming),
            null,
            playback.askBeforeResuming,
            { actions.onPlaybackSwitch(PlaybackSwitch.AskBeforeResuming, it) },
        ),
        SettingsRow.Toggle(
            "intro-timings",
            texts.string(R.string.settings_intro_timings),
            texts.string(R.string.settings_intro_timings_detail),
            playback.findIntroTimings,
            { actions.onPlaybackSwitch(PlaybackSwitch.FindIntroTimings, it) },
        ),
    ) + stepDownRow(playback, texts, open) + storageRows(state, actions, texts, open)
}
