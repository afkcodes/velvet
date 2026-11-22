package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchlistItem
import java.text.Collator
import java.util.Locale

internal fun titleKey(type: ContentType, id: String): String = "${type.value}:$id"

internal fun LibraryData.counts() = LibraryCounts(watchlist.size, continueWatching.size, watched.size)

/** The posters of [list], newest first, before any filter or sort. */
internal fun LibraryData.postersOf(list: LibraryList): List<LibraryPoster> =
    when (list) {
        LibraryList.Watchlist -> watchlist.map { it.toPoster() }
        LibraryList.Continue -> continueWatching.map { it.toPoster(list, PosterTags(progress = it.fraction())) }
        LibraryList.Watched -> watched.map { it.toPoster(list, PosterTags(watched = true)) }
    }

private fun WatchlistItem.toPoster() =
    LibraryPoster(
        key = "watchlist/${titleKey(type, id)}",
        type = type,
        id = id,
        name = name,
        poster = poster,
        // The viewer has not started it, so there is no "last watched" to be newer than.
        tags = PosterTags(),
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
    )

/** How far the viewer got, 0 to 1; null when the duration is not known. */
private fun WatchProgress.fraction(): Float? =
    if (duration.isPositive()) (position / duration).coerceIn(0.0, 1.0).toFloat() else null

/** [poster] with the "New episode" tag where the data says so. */
internal fun LibraryPoster.withNewEpisodeFrom(titles: Set<String>): LibraryPoster =
    if (videoId != null && titleKey(type, id) in titles) copy(tags = tags.copy(newEpisode = true)) else this

internal fun List<LibraryPoster>.filtered(filter: LibraryFilter): List<LibraryPoster> =
    filter.type?.let { type -> filter { it.type == type } } ?: this

/** Newest first is the order the lists come in; by title is alphabetical, ignoring case and accents. */
internal fun List<LibraryPoster>.sorted(sort: LibrarySort): List<LibraryPoster> =
    when (sort) {
        LibrarySort.Recent -> this
        LibrarySort.Title -> sortedWith(compareBy(titleCollator) { it.name })
    }

private val titleCollator: Collator = Collator.getInstance(Locale.ROOT).apply { strength = Collator.PRIMARY }
