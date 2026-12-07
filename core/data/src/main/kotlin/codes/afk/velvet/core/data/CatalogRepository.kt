package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.coroutines.flow.Flow

/**
 * One catalog of one add-on as a row on a screen. [catalog] is a stable key that is safe to use in lists and logs; the
 * names are the manifest's, for headings.
 */
public data class CatalogSource(val catalog: CatalogKey, val addonName: String, val catalogName: String)

/**
 * A row of titles. [canLoadMore] is true while the add-on can page further ([CatalogRepository.loadMore]). A row
 * [isWaiting] has nothing to show yet (never loaded, or too old to show) and is loaded once it comes near what the
 * viewer sees; it has no titles.
 */
public data class CatalogRow(
    val source: CatalogSource,
    val items: List<MetaPreview>,
    val canLoadMore: Boolean,
    val isWaiting: Boolean = false,
)

/** A catalog that could not be refreshed. Its row is shown from the cache while the cache is still usable. */
public data class CatalogFailure(val source: CatalogSource, val error: DomainError)

/**
 * What the home screen shows: the rows that have data (from the cache at once, replaced as add-ons answer), the
 * catalogs that failed, and whether anything is still being fetched. Some rows with some failures is a normal state.
 * [isOffline] is true while the device has no connection: nothing is fetched then, and the rows are whatever is
 * remembered, however old.
 */
public data class HomeRows(
    val rows: List<CatalogRow>,
    val failures: List<CatalogFailure>,
    val isRefreshing: Boolean,
    val isOffline: Boolean = false,
)

/**
 * What the see-all screen knows about one catalog: its names, the genres it can be filtered by (the options of the
 * manifest's `genre` extra; empty when it has none) and whether it can be paged. [genreRequired] is true when the
 * add-on will not list the catalog without a genre, so there is no "All".
 */
public data class CatalogInfo(
    val source: CatalogSource,
    val genres: List<String>,
    val genreRequired: Boolean,
    val canPage: Boolean,
)

/** A genre's first titles and where they came from: the [catalog] that listed them, and [genre] as it spells it. */
public data class GenreTitles(val catalog: CatalogKey, val genre: String, val titles: List<MetaPreview>)

/** How many catalogs Home refreshes at once: one answer is read while the next is on its way, and no more. */
public const val MAX_CATALOGS_REFRESHING: Int = 2

/** Catalogs for the home screen: cached first, refreshed behind it, honouring what each add-on said about freshness. */
public interface CatalogRepository {
    /**
     * Every catalog of every installed add-on, in add-on order, first page each, except catalogs that need an extra
     * argument (such as search). Emits every row at once from the cache: what is cached and may be shown, else a row
     * waiting for its titles. Only the catalogs [near] what the viewer sees (nearest first) are fetched, and only while
     * their cache is due (stale or expired, as each add-on's freshness says): at most [MAX_CATALOGS_REFRESHING] at a
     * time, the nearest first, each once while this is collected, the rows emitted again as each answers. A catalog far
     * from the viewer is not asked about; one add-on failing or being slow never holds up the others.
     */
    public fun homeRows(near: Flow<List<CatalogKey>>): Flow<HomeRows>

    /**
     * Fetches the page after the cached ones (the add-on's `skip` extra) and caches it, so [homeRows] emits the longer
     * row. Succeeds with the number of titles added; zero means the catalog has no more.
     */
    public suspend fun loadMore(source: CatalogSource): Outcome<Int>

    /**
     * The first page of titles of [type] in [genre] ("Drama"), for "More Drama" on a title's page: from the first
     * catalog, in add-on order, of that type that takes the genre through its `genre` extra and needs nothing else. It
     * is asked each time (a title's page asks once while it is open), not cached. [DomainError.NotFound] when no
     * installed catalog offers the genre. The answer names the catalog, so "See all" can open it on that genre.
     */
    public suspend fun titlesInGenre(type: ContentType, genre: String): Outcome<GenreTitles>

    /**
     * What Search offers to browse with nothing typed: up to eight genres of the first movie catalog, in add-on order,
     * that lists its genres (Action, Sci-Fi, Drama, Comedy, Crime, Thriller, History and Mystery first when it has
     * them), each with the backdrop of the first title the catalog lists in it that no earlier genre took (its poster
     * when the add-on gives no backdrop). A genre's page is kept a day, so this seldom asks anyone; offline only what
     * is kept is used, and a genre that could not be asked has no picture. Null when no catalog lists its genres.
     */
    public suspend fun browse(): Browse?

    /** What [catalog] offers, or null when its add-on is not installed (or switched off) or no longer has it. */
    public suspend fun info(catalog: CatalogKey): CatalogInfo?

    /**
     * One page of [catalog] straight from its add-on, for the see-all screen: [genre] is the add-on's `genre` extra
     * (null for no filter) and [skip] how many titles come before the page (the `skip` extra). An empty page means the
     * catalog has no more. Pages are not cached; the home rows keep their own cache.
     */
    public suspend fun page(catalog: CatalogKey, genre: String?, skip: Int): Outcome<List<MetaPreview>>

    /**
     * The posters of the titles already cached on the device, at most [limit] different ones: the first pages Home
     * shows, in add-on and catalog order, whatever their age. Emits again as the cache changes. It only reads the cache
     * and never asks an add-on for anything.
     */
    public fun cachedPosters(limit: Int): Flow<List<String>>

    /**
     * Caches the first page of the first catalog Home shows for the installed [addon], the request Home would make
     * first anyway, unless that page is already cached or the device is offline. It never fails: a catalog that does
     * not answer leaves the cache as it was.
     */
    public suspend fun cacheFirstPage(addon: AddonKey)
}
