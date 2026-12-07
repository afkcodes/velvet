package codes.afk.velvet.feature.library

import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.ContinueCardModel
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

private const val IMG = "https://img.example.net"

/** Made-up titles in every state the screens draw. The pictures are the fake artwork of the screenshot tests. */
internal object LibrarySamples {
    private val counts = LibraryCounts(watchlist = 12, continueWatching = 4, watched = 38)

    private fun poster(
        id: String,
        name: String,
        tags: PosterTags = PosterTags(),
        type: ContentType = ContentType.Movie,
        list: String = "watchlist",
    ) =
        LibraryPoster(
            "$list/${type.value}:$id",
            type,
            id,
            name,
            "$IMG/$id.jpg",
            tags,
            videoId = if (list == "continue") id else null,
        )

    private val watchlist =
        listOf(
            poster("tt1", "Slow Current", PosterTags(newEpisode = true), ContentType.Series),
            poster("tt2", "Harbour Lights"),
            poster("tt3", "The Night Desk", type = ContentType.Series),
            poster("tt4", "Salt and Ember"),
            poster("tt5", "Fallow"),
            poster("tt6", "A Quiet Engine", type = ContentType.Series),
            poster("tt7", "Lantern Row"),
            poster("tt8", "Glass Season"),
            poster("tt9", "Northbound"),
            poster("tt10", "The Long Tide", type = ContentType.Series),
            poster("tt11", "Ashfall"),
            poster("tt12", "Paper Moons"),
        )

    private fun loaded(
        list: LibraryList,
        posters: List<LibraryPoster>,
        filter: LibraryFilter = LibraryFilter.All,
        sort: LibrarySort = list.sorts().first(),
    ) = LibraryUiState(list, filter, sort, counts, LibraryContent.Loaded(posters.toImmutableList()))

    private fun card(
        id: String,
        name: String,
        label: String,
        fraction: Float,
        type: ContentType,
        episode: String = "2:3",
    ) =
        ContinueCardModel(
            videoId = if (type == ContentType.Series) "$id:$episode" else id,
            titleId = id,
            type = type,
            name = name,
            label = label,
            // What is left, as the label ends with it: the phone's card says it after the episode.
            timeLeft = label.substringAfterLast(" · "),
            fraction = fraction,
            artwork = "$IMG/$id-still.jpg",
        )

    /** What the phone's Continue Watching row holds. */
    val cards =
        persistentListOf(
            card("tt1", "Slow Current", "S2 · E3 · 31 min left", .37f, ContentType.Series),
            card("tt3", "The Night Desk", "S3 · E4 · 18 min left", .42f, ContentType.Series, episode = "3:4"),
            card("tt2", "Harbour Lights", "1 h 2 min left", .41f, ContentType.Movie),
        )

    val watchlistFull = loaded(LibraryList.Watchlist, watchlist)

    /** The phone's Library: Continue Watching over My List. */
    val phone = watchlistFull.copy(continueWatching = cards)

    val continueWatching =
        loaded(
            LibraryList.Continue,
            listOf(
                poster(
                    "tt1",
                    "Slow Current",
                    PosterTags(newEpisode = true, progress = 0.4f),
                    ContentType.Series,
                    "continue",
                ),
                poster("tt2", "Harbour Lights", PosterTags(progress = 0.42f), list = "continue"),
                poster("tt3", "The Night Desk", PosterTags(progress = 0.82f), ContentType.Series, "continue"),
                poster("tt4", "Salt and Ember", PosterTags(progress = 0.41f), list = "continue"),
            ),
        )

    val watched =
        loaded(
            LibraryList.Watched,
            listOf(
                poster("tt5", "Fallow", PosterTags(watched = true), list = "watched"),
                poster(
                    "tt6",
                    "A Quiet Engine",
                    PosterTags(watched = true, newEpisode = true),
                    ContentType.Series,
                    "watched",
                ),
                poster("tt7", "Lantern Row", PosterTags(watched = true), list = "watched"),
            ),
        )

    val sortedByTitle = loaded(LibraryList.Watchlist, watchlist.sortedBy { it.name }, sort = LibrarySort.Title)

    val seriesOnly =
        loaded(LibraryList.Watchlist, watchlist.filter { it.type == ContentType.Series }, filter = LibraryFilter.Series)
            .copy(continueWatching = cards.filter { it.type == ContentType.Series }.toImmutableList())

    val loading = LibraryUiState(counts = counts)

    val emptyWatchlist =
        LibraryUiState(
            counts = LibraryCounts(),
            content = LibraryContent.Empty(LibraryList.Watchlist, filtered = false),
        )

    /** My List is empty, and something is being watched. */
    val emptyMyListWhileWatching = emptyWatchlist.copy(continueWatching = cards)

    val emptyFiltered =
        LibraryUiState(
            filter = LibraryFilter.Series,
            counts = counts,
            content = LibraryContent.Empty(LibraryList.Watchlist, filtered = true),
        )

    val emptyContinue =
        LibraryUiState(
            LibraryList.Continue,
            sort = LibrarySort.Watched,
            counts = LibraryCounts(watchlist = 12),
            content = LibraryContent.Empty(LibraryList.Continue, filtered = false),
        )
}
