package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.isWatched
import java.time.Clock
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Finding the next episode may reach for the network; the menu opens without it after this long. */
private val NEXT_EPISODE_WAIT: Duration = 1.5.seconds

/**
 * A video marked watched whose length is not known is given this one, so it counts as watched to the end: the length
 * only matters for the 90 % rule, and a video that was never played has no other.
 */
private val NOMINAL_LENGTH: Duration = 1.seconds

/**
 * What a long press on a card offers and does, for every screen that has cards (Home, Search, Library, See all): one
 * place, so the menu is the same wherever a title is shown, and the screens (which may not depend on each other) share
 * it through the data layer.
 */
public class CardActions
@Inject
constructor(
    private val progress: ProgressRepository,
    private val watchlist: WatchlistRepository,
    private val meta: MetaRepository,
    private val clock: Clock,
) {
    /** The menu for [subject], from what is remembered about its title. */
    public suspend fun menuFor(subject: CardSubject): CardMenu {
        val latest = progress.latest(subject.title.type, subject.title.id).first()
        // What was recorded has the poster, which a wide continue-watching card does not carry.
        val title = latest?.title ?: subject.title
        val onList = watchlist.isOnWatchlist(title.type, title.id).first()
        return CardMenu(title, cardActionsOf(subject.copy(title = title), latest, onList, nextEpisodeId(latest)))
    }

    /**
     * Does [edit]. Failing to write to the device's own storage is [codes.afk.velvet.core.common.DomainError.Storage].
     */
    public suspend fun perform(edit: CardAction.Edit): Outcome<Unit> =
        when (edit) {
            is CardAction.AddToList -> watchlist.add(edit.title)
            is CardAction.RemoveFromList -> watchlist.remove(edit.type, edit.titleId)
            is CardAction.MarkWatched -> {
                val length = edit.duration.takeIf { it.isPositive() } ?: NOMINAL_LENGTH
                progress.record(edit.videoId, edit.title, position = length, duration = length)
            }
            is CardAction.MarkUnwatched -> progress.forget(edit.videoId)
            is CardAction.RemoveFromContinue -> progress.forget(edit.videoId)
        }

    private suspend fun nextEpisodeId(latest: WatchProgress?): String? {
        if (latest == null || latest.title.type != ContentType.Series || latest.isWatched) return null
        return withTimeoutOrNull(NEXT_EPISODE_WAIT) {
            val detail = (meta.meta(latest.title.type, latest.title.id).first() as? Outcome.Success)?.value
            detail?.let { nextEpisodeAfter(it.videos, latest.videoId, clock.instant())?.id }
        }
    }
}
