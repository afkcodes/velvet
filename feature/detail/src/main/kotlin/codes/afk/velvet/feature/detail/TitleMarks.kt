package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.data.CardActions
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import javax.inject.Inject
import kotlin.time.Duration
import kotlinx.coroutines.flow.Flow

/**
 * What the viewer has done with a title, and what they mark on it: My List and what they watched. The marks are the
 * long-press menu's own edits ([CardActions]), so a title is marked the same way from its page as from a card.
 */
internal class TitleMarks
@Inject
constructor(
    private val progress: ProgressRepository,
    private val watchlist: WatchlistRepository,
    private val actions: CardActions,
) {
    /** Where the viewer stopped in each video of the title, following changes. */
    fun progressOf(type: ContentType, id: String): Flow<List<WatchProgress>> = progress.titleProgress(type, id)

    /** Whether the title is on My List, following changes. */
    fun onMyList(type: ContentType, id: String): Flow<Boolean> = watchlist.isOnWatchlist(type, id)

    /** Does what [action] marks on [title]; [watched] is where the viewer stopped in its videos. */
    suspend fun apply(action: TitleAction, title: WatchedTitle, onMyList: Boolean, watched: List<WatchProgress>) {
        editsOf(action, title, onMyList, watched).forEach { actions.perform(it) }
    }
}

/**
 * The card edits that make [action] on [title]: a video marked watched keeps the length the player knew (zero when it
 * never played, which the edit makes a nominal one). The trailer marks nothing.
 */
internal fun editsOf(
    action: TitleAction,
    title: WatchedTitle,
    onMyList: Boolean,
    watched: List<WatchProgress>,
): List<CardAction.Edit> =
    when (action) {
        TitleAction.ToggleMyList ->
            listOf(if (onMyList) CardAction.RemoveFromList(title.type, title.id) else CardAction.AddToList(title))
        is TitleAction.MarkWatched -> {
            val lengths = watched.associate { it.videoId to it.duration }
            action.videoIds.map { CardAction.MarkWatched(title, it, lengths[it] ?: Duration.ZERO) }
        }
        is TitleAction.MarkUnwatched -> listOf(CardAction.MarkUnwatched(action.videoId))
        is TitleAction.StartOver -> listOf(CardAction.MarkUnwatched(action.videoId))
        is TitleAction.RemoveFromContinue -> listOf(CardAction.RemoveFromContinue(action.videoId))
        is TitleAction.WatchTrailer -> emptyList()
    }
