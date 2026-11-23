package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.database.CatalogStore
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CacheFreshness
import codes.afk.velvet.core.model.Cached
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.key
import java.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.first

/** A genre to browse: its name as the catalog spells it, and its tile's picture (null when none could be had). */
public data class BrowseGenre(val genre: String, val art: String?)

/** What Search offers to browse with nothing typed: [genres] of [catalog], each opening it on that genre. */
public data class Browse(val catalog: CatalogKey, val genres: List<BrowseGenre>)

/** At most this many genres are offered: two columns of four tiles, as `search.html` draws them. */
private const val BROWSE_GENRES = 8

/** The genres `search.html` offers, in its order; a catalog's other genres follow in its own. */
private val PreferredGenres = listOf("Action", "Sci-Fi", "Drama", "Comedy", "Crime", "Thriller", "History", "Mystery")

/**
 * A genre's page, which only lends its tile a picture, is kept a day whatever its add-on says; past that it is asked
 * again, and kept for a week more in case asking fails.
 */
internal val BrowsePageFreshness: CacheFreshness =
    CacheFreshness(maxAge = 1.days, staleRevalidate = Duration.ZERO, staleError = 7.days)

/** The catalog Browse offers the genres of, and those genres in the order the tiles show them. */
internal data class BrowseCatalog(val addon: Addon, val definition: CatalogDefinition, val genres: List<String>) {
    val key: CatalogKey = CatalogKey(addon.key, definition.type, definition.id)
}

/**
 * The first movie catalog, in add-on order, that lists its genres (the options of its `genre` extra) and needs nothing
 * else: Cinemeta's Popular. Null when none does.
 */
internal fun List<Addon>.browseCatalog(): BrowseCatalog? =
    asSequence()
        .flatMap { addon -> addon.manifest.catalogs.asSequence().map { addon to it } }
        .filter { (_, catalog) ->
            catalog.type == ContentType.Movie && catalog.extras.none { it.isRequired && it.name != GENRE }
        }
        .firstNotNullOfOrNull { (addon, catalog) ->
            val options = catalog.extras.firstOrNull { it.name == GENRE }?.options.orEmpty()
            if (options.isEmpty()) null else BrowseCatalog(addon, catalog, browseGenres(options))
        }

/**
 * Up to eight of a catalog's genres ([options], spelled as it spells them): those of `search.html` first, in its order
 * (Action, Sci-Fi, Drama, Comedy, Crime, Thriller, History, Mystery), then the catalog's others in its own order.
 */
internal fun browseGenres(options: List<String>): List<String> {
    val preferred = PreferredGenres.mapNotNull { wanted ->
        options.firstOrNull { it.equals(wanted, ignoreCase = true) }
    }
    return (preferred + options.filterNot { it in preferred }).distinct().take(BROWSE_GENRES)
}

/**
 * Where the page of a catalog in [genre] is kept: under the catalog's id and the genre, as the add-on's own path names
 * it (`top/genre=Action`). The home rows read only the catalogs' own ids, so they never see it.
 */
internal fun CatalogKey.inGenre(genre: String): CatalogKey = copy(catalogId = "$catalogId/$GENRE=$genre")

/**
 * Each genre's picture, from its page ([pages], in the tiles' order): the backdrop (else the poster) of the first title
 * no earlier genre took, so the tiles do not repeat a picture when one film leads several genres; a page whose titles
 * are all taken lends its first. Null for a genre without a page.
 */
internal fun distinctArt(pages: List<List<MetaPreview>?>): List<String?> {
    val taken = mutableSetOf<String>()
    return pages.map { page ->
        val title = page?.firstOrNull { it.id !in taken } ?: page?.firstOrNull()
        title?.let {
            taken += it.id
            it.background ?: it.poster
        }
    }
}

/**
 * How [CatalogRepository.browse] is answered: the genres of the [browseCatalog], each with the picture of the first
 * title the catalog lists in it, from a page kept a day in the catalog cache ([store]).
 */
internal class GenreBrowsing(
    private val addons: AddonRepository,
    private val network: NetworkMonitor,
    private val client: AddonClient,
    private val store: CatalogStore,
    private val clock: Clock,
) {
    suspend fun browse(): Browse? {
        val found = addons.addons.first().browseCatalog() ?: return null
        val online = network.isOnline.first()
        val pages = found.genres.mapParallel { genrePage(found, it, online) }
        return Browse(found.key, found.genres.zip(distinctArt(pages), ::BrowseGenre))
    }

    /** What [found] lists in [genre]: its page kept within the day, else asked for; null when there is none. */
    private suspend fun genrePage(found: BrowseCatalog, genre: String, online: Boolean): List<MetaPreview>? {
        val key = found.key.inGenre(genre)
        val now = clock.instant()
        val kept = (storage { store.firstPage(key) } as? Outcome.Success)?.value
        val page =
            when {
                kept != null && (!online || kept.state(now, CacheDefaults.Catalog) == CacheState.Fresh) -> kept.value
                !online -> null
                else ->
                    fetchGenrePage(found, key, genre)
                        ?: kept?.takeIf { it.usableOnError(now, CacheDefaults.Catalog) }?.value
            }
        return page
    }

    /** [genre]'s first page of [found], kept under [key] for a day; null when the add-on did not answer. */
    private suspend fun fetchGenrePage(found: BrowseCatalog, key: CatalogKey, genre: String): List<MetaPreview>? {
        val answer = client.catalog(found.addon, found.definition.type, found.definition.id, mapOf(GENRE to genre))
        val page = (answer as? Outcome.Success)?.value?.value ?: return null
        storage { store.replaceCatalog(key, Cached(page, clock.instant(), BrowsePageFreshness)) }
        return page
    }
}
