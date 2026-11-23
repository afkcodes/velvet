package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.model.WatchlistItem
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.TitleArt
import java.text.Collator
import java.time.Instant
import java.util.Locale

internal fun titleKey(type: ContentType, id: String): String = "${type.value}:$id"

internal fun LibraryData.counts() = LibraryCounts(watchlist.size, continueWatching.size, watched.size)

/** Every title the lists hold, once each, as a card would ask for its art. */
internal fun LibraryData.titles(): List<MetaPreview> {
    val saved = watchlist.map { MetaPreview(it.id, it.type, it.name, it.poster, null, null, emptyList()) }
    val played =
        (continueWatching + watched).map {
            MetaPreview(it.title.id, it.title.type, it.title.name, it.title.poster, null, null, emptyList())
        }
    return (saved + played).distinctBy { titleKey(it.type, it.id) }
}

/** [this] poster with the backdrop and logo of its title in [art] (by [titleKey]), when there is any. */
internal fun LibraryPoster.withArtFrom(art: Map<String, MetaPreview>): LibraryPoster {
    val known = art[titleKey(type, id)] ?: return this
    return copy(background = known.background, logo = known.logo)
}

/** What this poster's card shows. */
internal val LibraryPoster.art: TitleArt
    get() = TitleArt(name, background, logo, poster)

/** The posters of [list], newest first, before any filter or sort. */
internal fun LibraryData.postersOf(list: LibraryList): List<LibraryPoster> =
    when (list) {
        LibraryList.Watchlist -> watchlist.map { it.toPoster(lastWatched[titleKey(it.type, it.id)]) }
        LibraryList.Continue -> continueWatching.map { it.toPoster(list, PosterTags(progress = it.fraction())) }
        LibraryList.Watched -> watched.map { it.toPoster(list, PosterTags(watched = true)) }
    }

private fun WatchlistItem.toPoster(watchedAt: Instant?) =
    LibraryPoster(
        key = "watchlist/${titleKey(type, id)}",
        type = type,
        id = id,
        name = name,
        poster = poster,
        // The viewer has not started it, so there is no "last watched" to be newer than.
        tags = PosterTags(),
        watchedAt = watchedAt,
    )

private fun WatchProgress.toPoster(list: LibraryList, tags: PosterTags) =
    LibraryPoster(
        key = "${list.name.lowercase()}/${titleKey(title.type, title.id)}",
        type = title.type,
        id = title.id,
        name = title.name,
        poster = title.poster,
        tags = tags,
        videoId = videoId,
        watchedAt = updatedAt,
    )

/** The card subject of a poster; [inContinue] is true on the Continue list, whose cards can leave it. */
internal fun LibraryPoster.toSubject(inContinue: Boolean): CardSubject =
    CardSubject(WatchedTitle(id, type, name, poster), inContinue)

/** How far the viewer got, 0 to 1; null when the duration is not known. */
private fun WatchProgress.fraction(): Float? =
    if (duration.isPositive()) (position / duration).coerceIn(0.0, 1.0).toFloat() else null

/**
 * [poster] with the "New episode" tag where the data says so: a series the viewer has watched, on any list (My List
 * included), with an episode out after the last one watched.
 */
internal fun LibraryPoster.withNewEpisodeFrom(titles: Set<String>): LibraryPoster =
    if (titleKey(type, id) in titles) copy(tags = tags.copy(newEpisode = true)) else this

/** The continue-watching cards of [filter]'s kind. */
internal fun List<ContinueCardModel>.admitted(filter: LibraryFilter): List<ContinueCardModel> =
    filter.type?.let { type -> filter { it.type == type } } ?: this

internal fun List<LibraryPoster>.filtered(filter: LibraryFilter): List<LibraryPoster> =
    filter.type?.let { type -> filter { it.type == type } } ?: this

/**
 * Added is the order the lists come in (newest first); by title is alphabetical, ignoring case and accents; watched
 * puts the most recently watched first and the titles never watched last, each group keeping the order it came in.
 */
internal fun List<LibraryPoster>.sorted(sort: LibrarySort): List<LibraryPoster> =
    when (sort) {
        LibrarySort.Added -> this
        LibrarySort.Title -> sortedWith(compareBy(titleCollator) { it.name })
        LibrarySort.Watched -> sortedWith(compareByDescending(nullsFirst<Instant>()) { it.watchedAt })
    }

private val titleCollator: Collator = Collator.getInstance(Locale.ROOT).apply { strength = Collator.PRIMARY }
