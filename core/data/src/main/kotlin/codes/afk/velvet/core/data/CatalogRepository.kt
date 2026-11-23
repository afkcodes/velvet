package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import kotlinx.coroutines.flow.Flow

/**
 * One catalog of one add-on as a row on a screen. [catalog] is a stable key that is safe to use in lists and logs; the
 * names are the manifest's, for headings.
 */
public data class CatalogSource(val catalog: CatalogKey, val addonName: String, val catalogName: String)

/** A row of titles. [canLoadMore] is true while the add-on can page further ([CatalogRepository.loadMore]). */
public data class CatalogRow(val source: CatalogSource, val items: List<MetaPreview>, val canLoadMore: Boolean)

/** A catalog that could not be refreshed. Its row is shown from the cache while the cache is still usable. */
public data class CatalogFailure(val source: CatalogSource, val error: DomainError)

/**
 * What the home screen shows: the rows that have data (from the cache at once, replaced as add-ons answer), the
 * catalogs that failed, and whether anything is still being fetched. Some rows with some failures is a normal state.
 */
public data class HomeRows(val rows: List<CatalogRow>, val failures: List<CatalogFailure>, val isRefreshing: Boolean)

/** Catalogs for the home screen: cached first, refreshed behind it, honouring what each add-on said about freshness. */
public interface CatalogRepository {
    /**
     * Every catalog of every installed add-on, in add-on order, first page each, except catalogs that need an extra
     * argument (such as search). Emits the cache first; catalogs that are stale are fetched in parallel and the rows
     * are emitted again as each answers. One add-on failing or being slow never holds up the others.
     */
    public fun homeRows(): Flow<HomeRows>

    /**
     * Fetches the page after the cached ones (the add-on's `skip` extra) and caches it, so [homeRows] emits the longer
     * row. Succeeds with the number of titles added; zero means the catalog has no more.
     */
    public suspend fun loadMore(source: CatalogSource): Outcome<Int>

    /**
     * The first page of titles of [type] in [genre] ("Drama"), for "More Drama" on a title's page: from the first
     * catalog, in add-on order, of that type that takes the genre through its `genre` extra and needs nothing else. It
     * is asked each time (a title's page asks once while it is open), not cached. [DomainError.NotFound] when no
     * installed catalog offers the genre.
     */
    public suspend fun titlesInGenre(type: ContentType, genre: String): Outcome<List<MetaPreview>>
}
