package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.EpisodeRef
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.model.VideoUnderWay
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.isInProgress
import java.time.Clock
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Looking up a series' episodes may reach for the network; the menu opens without them after this long. */
private val EPISODES_WAIT: Duration = 1.5.seconds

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
    /**
     * The menu for [subject], from what is remembered about its title. Its head is about the video under way, when one
     * is: for an episode its name and the one after it come from the series' episodes, looked up for as long as
     * [EPISODES_WAIT] allows.
     */
    public suspend fun menuFor(subject: CardSubject): CardMenu {
        val latest = progress.latest(subject.title.type, subject.title.id).first()
        // What was recorded has the poster, which a wide continue-watching card does not carry.
        val title = latest?.title ?: subject.title
        val onList = watchlist.isOnWatchlist(title.type, title.id).first()
        val underWay = latest?.takeIf { it.isInProgress }
        val episodes = underWay?.let { episodesOf(it) }.orEmpty()
        val next = underWay?.let { nextEpisodeAfter(episodes, it.videoId, clock.instant())?.id }
        return CardMenu(
            title = title,
            actions = cardActionsOf(subject.copy(title = title), latest, onList, next),
            underWay =
                underWay?.let { VideoUnderWay(it.videoId, episodes.nameOf(it.videoId), it.position, it.duration) },
            still = subject.still,
        )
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

    /**
     * The episodes of the series [underWay] is in, or none for a movie or a series that cannot be looked up in time.
     */
    private suspend fun episodesOf(underWay: WatchProgress): List<Video> {
        if (underWay.title.type != ContentType.Series) return emptyList()
        return withTimeoutOrNull(EPISODES_WAIT) {
                (meta.meta(underWay.title.type, underWay.title.id).first() as? Outcome.Success)?.value?.videos
            }
            .orEmpty()
    }
}

/** The name the add-on gives the episode [videoId] (by its id, else by its season and number), when it gives one. */
private fun List<Video>.nameOf(videoId: String): String? {
    val place = EpisodeRef.of(videoId)
    val episode =
        firstOrNull { it.id == videoId }
            ?: place?.let { firstOrNull { video -> video.season == it.season && video.episode == it.number } }
    return episode?.title?.takeIf { it.isNotBlank() }
}
