package codes.afk.velvet.core.testing

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.map
import codes.afk.velvet.core.data.Browse
import codes.afk.velvet.core.data.CatalogInfo
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.GenreTitles
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * A [CatalogRepository] that shows whatever [rows] holds, answers [titlesInGenre] from what the test registers with
 * [respondGenre] (anything else: not found), and records the requests.
 */
public class FakeCatalogRepository(initial: HomeRows = HomeRows(emptyList(), emptyList(), isRefreshing = false)) :
    CatalogRepository {
    /** The rows [homeRows] emits; set `value` to push new ones. */
    public val rows: MutableStateFlow<HomeRows> = MutableStateFlow(initial)

    /** What [loadMore] answers. */
    public var loadMoreOutcome: Outcome<Int> = Outcome.Success(0)

    /** The sources [loadMore] was asked for. */
    public val loadMoreRequests: MutableList<CatalogSource> = mutableListOf()

    private val genres = mutableMapOf<Pair<ContentType, String>, Outcome<GenreTitles>>()

    /** The `(type, genre)` pairs [titlesInGenre] was asked for. */
    public val genreRequests: MutableList<Pair<ContentType, String>> = mutableListOf()

    /** Makes [titlesInGenre] answer [outcome] for [genre] of [type], as listed by [catalog]. */
    public fun respondGenre(
        type: ContentType,
        genre: String,
        outcome: Outcome<List<MetaPreview>>,
        catalog: CatalogKey = CatalogKey(AddonKey("genre-catalogs"), type, "top"),
    ) {
        genres[type to genre] = outcome.map { GenreTitles(catalog, genre, it) }
    }

    /** What [info] answers for each catalog; a catalog not listed is not found. */
    public val infos: MutableMap<CatalogKey, CatalogInfo> = mutableMapOf()

    private val pages = mutableMapOf<Triple<CatalogKey, String?, Int>, Outcome<List<MetaPreview>>>()

    /** The `(genre, skip)` pairs [page] was asked for, per catalog. */
    public val pageRequests: MutableList<Triple<CatalogKey, String?, Int>> = mutableListOf()

    /** Makes [page] answer [outcome] for [genre] and [skip]; any other page is empty (the end). */
    public fun respondPage(catalog: CatalogKey, genre: String?, skip: Int, outcome: Outcome<List<MetaPreview>>) {
        pages[Triple(catalog, genre, skip)] = outcome
    }

    /** How many times [homeRows] was collected. */
    public var homeRowsCollections: Int = 0
        private set

    /** The catalogs the screen last said were near the viewer (what the real one would load), nearest first. */
    public val near: MutableStateFlow<List<CatalogKey>> = MutableStateFlow(emptyList())

    override fun homeRows(near: Flow<List<CatalogKey>>): Flow<HomeRows> {
        homeRowsCollections++
        return channelFlow {
            launch { near.collect { this@FakeCatalogRepository.near.value = it } }
            rows.collect { send(it) }
        }
    }

    override suspend fun info(catalog: CatalogKey): CatalogInfo? = infos[catalog]

    override suspend fun page(catalog: CatalogKey, genre: String?, skip: Int): Outcome<List<MetaPreview>> {
        val request = Triple(catalog, genre, skip)
        pageRequests += request
        return pages[request] ?: Outcome.Success(emptyList())
    }

    override suspend fun titlesInGenre(type: ContentType, genre: String): Outcome<GenreTitles> {
        genreRequests += type to genre
        return genres[type to genre] ?: Outcome.Failure(DomainError.NotFound)
    }

    override suspend fun loadMore(source: CatalogSource): Outcome<Int> {
        loadMoreRequests += source
        return loadMoreOutcome
    }

    /** The posters [cachedPosters] emits (cut to the limit asked); set `value` to push new ones. */
    public val cached: MutableStateFlow<List<String>> = MutableStateFlow(emptyList())

    /** The add-ons [cacheFirstPage] was asked for. */
    public val cacheFirstPageRequests: MutableList<AddonKey> = mutableListOf()

    override fun cachedPosters(limit: Int): Flow<List<String>> = cached.map { it.take(limit) }

    override suspend fun cacheFirstPage(addon: AddonKey) {
        cacheFirstPageRequests += addon
    }

    /** What [browse] answers: null, no catalog lists its genres, until the test says otherwise. */
    public var browse: Browse? = null

    /** How many times [browse] was asked. */
    public var browseRequests: Int = 0
        private set

    override suspend fun browse(): Browse? {
        browseRequests++
        return browse
    }
}
