package codes.afk.velvet.feature.player.ui.phone

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.component.SheetBack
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
            PlayerPanel.Cast -> panel.takeIf { cast != null }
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
 * phone's player is the player's own sheet over the film, a panel at the side in landscape). A panel opening raises its
 * sheet; a panel opening from another (More's Sleep timer, the Subtitle delay under the subtitles) shows its sheet in
 * place of the other's, never going away between them, with the way back to the other ([PlayerUiState.panelFrom]) as an
 * arrow before its name and on Back; the panel closing (a track chosen, an episode starting, the stats, the lock) puts
 * it away. A sheet put away by the viewer (a tap on the film, Back, a pull, a choice) closes its panel.
 */
@Composable
internal fun FollowPanel(state: PlayerUiState, actions: PlayerActions, sheet: SheetState) {
    val latest = rememberUpdatedState(state)
    val panel = state.sheetPanel
    val from = state.panelFrom
    val backLabel = stringResource(R.string.player_back)
    LaunchedEffect(panel, from) {
        val back = SheetBack(backLabel, actions.controls::onPanelBack).takeIf { from != PlayerPanel.None }
        val content = panel?.let { playerSheet(it, latest, actions, back) }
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
 * The sheet [panel] shows: its name, which stays at its top, over what it offers, drawn from the [latest] state as it
 * changes (a delay as it steps, the chapter playing), and [back] for a panel opened from another. Told it went, it
 * closes the panel, unless the panel has already moved on: to another panel, whose sheet took its place, or to none.
 */
private fun playerSheet(
    panel: PlayerPanel,
    latest: State<PlayerUiState>,
    actions: PlayerActions,
    back: SheetBack?,
): SheetContent? {
    val close = { if (latest.value.sheetPanel == panel) actions.controls.onClosePanel() }
    val parts = sheetParts(panel, latest, actions, back) ?: return null
    return SheetContent(head = parts.head, body = parts.body, tag = sheetTag(panel), back = back, onDismissed = close)
}

/** What a sheet shows: its [head], which stays at its top, and what it offers under it ([body]). */
private class Parts(val head: @Composable () -> Unit, val body: @Composable () -> Unit)

/** A sheet under its name ([title]), with the way [back] before it for one opened from another. */
private fun titled(@StringRes title: Int, back: SheetBack?, body: @Composable () -> Unit) =
    Parts({ SheetTitle(stringResource(title), back = back) }, body)

/** The sheet [panel] shows: More, Subtitles & Audio and the episodes here, a single setting in [settingSheet]. */
private fun sheetParts(panel: PlayerPanel, latest: State<PlayerUiState>, actions: PlayerActions, back: SheetBack?) =
    when (panel) {
        PlayerPanel.Episodes ->
            Parts(
                head = { lastOf(latest.value.episodes)?.let { EpisodesHead(it, actions) } },
                body = { lastOf(latest.value.episodes)?.let { EpisodeList(it, actions) } },
            )
        PlayerPanel.Menu -> titled(R.string.player_more, back) { MoreActions(latest.value, actions) }
        PlayerPanel.Audio,
        PlayerPanel.Subtitles ->
            titled(R.string.player_tracks, back) {
                TracksSheet(latest.value, actions, opensAtAudio = panel == PlayerPanel.Audio)
            }
        else -> settingSheet(panel, latest, actions)?.let { titled(it.title, back, it.body) }
    }

/** A sheet under its name ([title]): a setting's choices, a delay's stepper, what the release is. */
private class Titled(@param:StringRes val title: Int, val body: @Composable () -> Unit)

/** The sheet of a single setting [panel] shows under its name, or null for a sheet of another kind. */
private fun settingSheet(panel: PlayerPanel, latest: State<PlayerUiState>, actions: PlayerActions): Titled? =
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
        PlayerPanel.Cast -> Titled(R.string.player_cast) { CastList(latest.value.cast) }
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
