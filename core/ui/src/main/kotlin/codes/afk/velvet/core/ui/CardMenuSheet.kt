package codes.afk.velvet.core.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHead
import codes.afk.velvet.core.designsystem.component.sheetHeadArtSize
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.VideoUnderWay
import kotlinx.collections.immutable.toImmutableList

/** What the card menu's sheet is about, so a screen and its tests can tell whether it is up. */
public const val CARD_MENU_SHEET: String = "card-menu"

/**
 * A screen's long-press menu as the one sheet (the mock's `m-sheet.html`), the same on every page with cards. While
 * [menu] is open the sheet stands over the page: the title at its head (the still the card showed, else its poster; for
 * a video under way where the viewer stopped and how far in), then what can be done with it. Choosing one calls
 * [onAction] and lowers it; the sheet going any other way (the dim, Back, a pull down) calls [onDismiss]. A menu that
 * closes while the sheet is up lowers it. Where there is no sheet (TV, a screen alone in a test) it does nothing.
 */
@Composable
public fun CardMenuSheet(menu: CardMenu?, onAction: (CardAction) -> Unit, onDismiss: () -> Unit) {
    val sheet = LocalSheet.current ?: return
    val resources = LocalResources.current
    val current = rememberUpdatedState(menu)
    val choose = rememberUpdatedState(onAction)
    val dismiss = rememberUpdatedState(onDismiss)
    LaunchedEffect(sheet, menu) {
        when {
            menu != null ->
                sheet.show(
                    cardMenuContent(menu, resources, { choose.value(it) }) {
                        // A menu replaced by another while up is not dismissed: only the one still open is.
                        if (current.value == menu) dismiss.value()
                    }
                )
            sheet.isShowing(CARD_MENU_SHEET) -> sheet.dismiss()
        }
    }
}

/** The sheet of [menu]: its head and its rows. [onDismissed] is told only when the sheet goes without a choice. */
private fun cardMenuContent(
    menu: CardMenu,
    resources: Resources,
    onAction: (CardAction) -> Unit,
    onDismissed: () -> Unit,
): SheetContent {
    var chosen = false
    return SheetContent(
        head = { CardMenuHead(menu) },
        actions =
            cardMenuRows(menu, resources)
                .map { row ->
                    SheetAction(
                        row.icon,
                        row.label,
                        onClick = {
                            chosen = true
                            onAction(row.action)
                        },
                        value = row.value,
                        primary = row.primary,
                    )
                }
                .toImmutableList(),
        tag = CARD_MENU_SHEET,
        onDismissed = { if (!chosen) onDismissed() },
    )
}

@Composable
private fun CardMenuHead(menu: CardMenu) {
    val wide = menu.still != null
    val size = sheetHeadArtSize(wide)
    val art = (menu.still ?: menu.title.poster)?.let { rememberArtwork(it, size.width, size.height, arrives = true) }
    val underWay = menu.underWay
    SheetHead(
        menu.title.name,
        line = underWay?.let(::underWayLine),
        art = art,
        wide = wide,
        progress = underWay?.takeIf { it.duration.isPositive() }?.let { fractionOf(it.position, it.duration) },
    )
}

/** One row of a card's menu: its glyph, its words, what it is about at its end, and the action it chooses. */
internal data class CardMenuRow(
    val action: CardAction,
    val icon: VelvetGlyph,
    val label: String,
    val value: String? = null,
    val primary: Boolean = false,
)

/**
 * The rows of [menu] in its order, as the mock words them: Resume "S2 · E3" or Play (the first, whole), Go to the
 * title, Play the next episode with "E4", Mark (this episode) watched or unwatched, In My List with "Remove" or Add to
 * My List, Remove from Continue Watching.
 */
internal fun cardMenuRows(menu: CardMenu, resources: Resources): List<CardMenuRow> =
    menu.actions.map { action ->
        when (action) {
            is CardAction.Go -> goRow(action, menu, resources)
            is CardAction.Edit -> editRow(action, resources)
        }
    }

private fun goRow(action: CardAction.Go, menu: CardMenu, resources: Resources): CardMenuRow =
    when (action) {
        is CardAction.Resume -> {
            val label =
                episodeLabel(action.videoId)?.let { resources.getString(R.string.card_menu_resume_episode, it) }
                    ?: resources.getString(R.string.card_menu_resume)
            CardMenuRow(action, VelvetGlyph.Play, label, primary = true)
        }
        is CardAction.Play ->
            CardMenuRow(action, VelvetGlyph.Play, resources.getString(R.string.card_menu_play), primary = true)
        is CardAction.GoToTitle ->
            CardMenuRow(action, VelvetGlyph.Info, resources.getString(R.string.card_menu_go_to, menu.title.name))
        is CardAction.PlayNext ->
            CardMenuRow(
                action,
                VelvetGlyph.NextEpisode,
                resources.getString(R.string.card_menu_play_next),
                value = nextEpisodeValue(action.videoId, menu.underWay?.videoId),
            )
    }

private fun editRow(action: CardAction.Edit, resources: Resources): CardMenuRow =
    when (action) {
        is CardAction.MarkWatched ->
            CardMenuRow(action, VelvetGlyph.Watched, resources.watchedLabel(action.videoId, watched = true))
        is CardAction.MarkUnwatched ->
            CardMenuRow(action, VelvetGlyph.EyeOff, resources.watchedLabel(action.videoId, watched = false))
        is CardAction.RemoveFromList ->
            CardMenuRow(
                action,
                VelvetGlyph.Check,
                resources.getString(R.string.card_menu_in_list),
                value = resources.getString(R.string.card_menu_remove),
            )
        is CardAction.AddToList ->
            CardMenuRow(action, VelvetGlyph.Plus, resources.getString(R.string.card_menu_add_to_list))
        is CardAction.RemoveFromContinue ->
            CardMenuRow(action, VelvetGlyph.Close, resources.getString(R.string.card_menu_remove_from_continue))
    }

/** "Mark this episode watched" for an episode, "Mark watched" for a movie; and the same for unwatched. */
private fun Resources.watchedLabel(videoId: String, watched: Boolean): String {
    val episode = episodeOf(videoId) != null
    return getString(
        when {
            watched && episode -> R.string.card_menu_mark_episode_watched
            watched -> R.string.card_menu_mark_watched
            episode -> R.string.card_menu_mark_episode_unwatched
            else -> R.string.card_menu_mark_unwatched
        }
    )
}

/**
 * What "Play the next episode" says it plays: "E4" in the season of the episode under way ([currentVideoId]), "S3 · E1"
 * when it starts another.
 */
internal fun nextEpisodeValue(nextVideoId: String, currentVideoId: String?): String? {
    val (season, episode) = episodeOf(nextVideoId) ?: return null
    val sameSeason = currentVideoId?.let(::episodeOf)?.first == season
    return if (sameSeason) "E$episode" else episodeLabel(nextVideoId)
}

/**
 * The line under the title for a video under way, as the mock writes it: "S2 · E3 · Who Is Alive? · 31 min left", each
 * part only when known; null when none is.
 */
internal fun underWayLine(video: VideoUnderWay): String? =
    listOfNotNull(episodeLabel(video.videoId), video.episodeName, timeLeftLabel(video.position, video.duration))
        .joinToString(" · ")
        .ifEmpty { null }
