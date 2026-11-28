package codes.afk.velvet.feature.player.ui.phone

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R

/** What the phone's sheet is about while [panel] is open, so a test can tell which sheet is up. */
internal fun sheetTag(panel: PlayerPanel): String = "player:sheet:${panel.name}"

/**
 * The panel whose sheet the phone shows for this state: every panel has one, once what it shows is known. The episodes
 * are looked up as their panel opens and their sheet rises when they are there; a file without chapters, or a release
 * not yet known, has nothing to show.
 */
internal val PlayerUiState.sheetPanel: PlayerPanel?
    get() =
        when (panel) {
            PlayerPanel.None -> null
            PlayerPanel.Chapters -> panel.takeIf { chapters.list.isNotEmpty() }
            PlayerPanel.About -> panel.takeIf { about != null }
            PlayerPanel.Episodes -> panel.takeIf { episodes != null }
            PlayerPanel.Audio,
            PlayerPanel.Subtitles,
            PlayerPanel.Menu,
            PlayerPanel.Speed,
            PlayerPanel.Fit,
            PlayerPanel.Sleep,
            PlayerPanel.AudioDelay,
            PlayerPanel.SubtitleDelay -> panel
        }

/**
 * Keeps the player's [sheet] showing what [PlayerUiState.panel] says (ADR 0015, amended 2026-11-28: every menu of the
 * phone's player is the app's sheet, fogged over the film). A panel opening raises its sheet; a panel opening from
 * another (More's Sleep timer, the Subtitle delay under the subtitles) shows its sheet in place of the other's, the
 * sheet changing height on its own spring and never going down between them; the panel closing (a track chosen, an
 * episode starting, the stats, the lock) lowers it. A sheet lowered by the viewer (the dim, Back, a pull, a choice)
 * closes its panel.
 */
@Composable
internal fun FollowPanel(state: PlayerUiState, actions: PlayerActions, sheet: SheetState) {
    val latest = rememberUpdatedState(state)
    val panel = state.sheetPanel
    LaunchedEffect(panel) {
        val content = panel?.let { playerSheet(it, latest, actions) }
        if (content != null) {
            sheet.show(content)
        } else {
            // The seasons' picker over the episodes gives them back as it goes: they go too.
            sheet.dismiss()
            sheet.dismiss()
        }
    }
}

/**
 * The sheet [panel] shows, drawn from the [latest] state as it changes (a delay as it steps, the chapter playing). Told
 * it went, it closes the panel, unless the panel has already moved on: to another panel, whose sheet took its place, or
 * to none.
 */
private fun playerSheet(panel: PlayerPanel, latest: State<PlayerUiState>, actions: PlayerActions): SheetContent? {
    val close = { if (latest.value.sheetPanel == panel) actions.controls.onClosePanel() }
    val tag = sheetTag(panel)
    titledSheet(panel, latest, actions)?.let { titled ->
        return SheetContent(
            head = { SheetTitle(stringResource(titled.title)) },
            body = titled.body,
            tag = tag,
            onDismissed = close,
        )
    }
    return when (panel) {
        PlayerPanel.Menu -> SheetContent(body = { MoreActions(latest.value, actions) }, tag = tag, onDismissed = close)
        PlayerPanel.Audio,
        PlayerPanel.Subtitles ->
            SheetContent(
                body = { TracksSheet(latest.value, actions, opensAtAudio = panel == PlayerPanel.Audio) },
                tag = tag,
                onDismissed = close,
            )
        PlayerPanel.Episodes ->
            SheetContent(
                head = { lastOf(latest.value.episodes)?.let { EpisodesHead(it, actions) } },
                body = { lastOf(latest.value.episodes)?.let { EpisodeList(it, actions) } },
                tag = tag,
                onDismissed = close,
            )
        else -> null
    }
}

/** A sheet under its name ([title]): a setting's choices, a delay's stepper, what the release is. */
private class Titled(@param:StringRes val title: Int, val body: @Composable () -> Unit)

/** The sheet [panel] shows under its name, or null for a sheet of another kind. */
private fun titledSheet(panel: PlayerPanel, latest: State<PlayerUiState>, actions: PlayerActions): Titled? =
    when (panel) {
        PlayerPanel.Speed -> Titled(R.string.player_speed) { SpeedChoices(latest.value.tuning.speed, actions) }
        PlayerPanel.Fit -> Titled(R.string.player_picture) { FitChoices(latest.value.tuning.fit, actions) }
        PlayerPanel.Sleep -> Titled(R.string.player_sleep) { SleepChoices(latest.value.tuning, actions) }
        PlayerPanel.Chapters -> Titled(R.string.player_chapters) { ChapterChoices(latest.value.chapters, actions) }
        PlayerPanel.AudioDelay ->
            Titled(R.string.player_audio_delay) {
                DelayStepper(audio = true, latest.value.tuning.audioDelayMs, actions)
            }
        PlayerPanel.SubtitleDelay ->
            Titled(R.string.player_subtitle_delay) {
                DelayStepper(audio = false, latest.value.tuning.subtitleDelayMs, actions)
            }
        PlayerPanel.About -> Titled(R.string.player_about) { AboutRelease(latest.value.about, actions) }
        else -> null
    }

/** What was last given, kept so a sheet going down shows what it showed. Plain: composition writes it. */
private class Kept<T : Any>(var value: T?)

/**
 * [value], or what it last was while it is null: the episodes are cleared as their panel closes, and the sheet that
 * showed them goes down as it was.
 */
@Composable
private fun <T : Any> lastOf(value: T?): T? {
    val kept = remember { Kept<T>(null) }
    if (value != null) kept.value = value
    return kept.value
}
