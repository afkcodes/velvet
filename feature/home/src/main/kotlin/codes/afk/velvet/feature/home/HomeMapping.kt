package codes.afk.velvet.feature.home

import codes.afk.velvet.core.data.CardArt
import codes.afk.velvet.core.data.CatalogRow
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.artKey
import codes.afk.velvet.core.data.filledWith
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.ui.ContinueCardModel
import java.util.IdentityHashMap
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** The row's identity: stable across refreshes, free of the add-on's URL. */
internal val CatalogSource.rowKey: String
    get() = "${catalog.addon.value}/${catalog.type.value}/${catalog.catalogId}"

/**
 * What a row is called. Add-ons name catalogs for what they rank ("Popular"), and one add-on often gives the same name
 * to a movie and a series catalog, so a name that does not already say its type gets the type's plural noun, as the
 * Home mock writes it: "Popular Movies", "Popular Series". Types other than movie and series are named by their
 * protocol name.
 */
internal val CatalogSource.heading: String
    get() {
        val (noun, root) =
            when (val type = catalog.type) {
                ContentType.Movie -> "Movies" to "movie"
                ContentType.Series -> "Series" to "series"
                else -> type.value to type.value
            }
        return if (catalogName.contains(root, ignoreCase = true)) catalogName else "$catalogName $noun"
    }

private fun CatalogRow.toUi(): RowUi =
    RowUi(
        key = source.rowKey,
        heading = source.heading,
        source = source.addonName,
        titles = items.toImmutableList(),
        canLoadMore = canLoadMore,
        catalog = source.catalog,
        isWaiting = isWaiting,
    )

/**
 * The rows' screen forms, kept by their very rows: the repository hands an unchanged row over again as the same object,
 * so it keeps its very form, nothing reads it again, and its composables skip. Only the latest rows are kept.
 */
internal class RowUis {
    private var kept = IdentityHashMap<CatalogRow, RowUi>()

    fun of(rows: List<CatalogRow>): List<RowUi> {
        val next = IdentityHashMap<CatalogRow, RowUi>(rows.size)
        val shown = rows.map { row -> next.getOrPut(row) { kept[row] ?: row.toUi() } }
        kept = next
        return shown
    }
}

/**
 * These rows with the art [found] for titles that lack it, by their art key; a row it changes nothing in stays as it
 * is.
 */
internal fun HomeRows.filledWith(found: Map<String, CardArt>): HomeRows =
    if (found.isEmpty()) this else copy(rows = rows.map { it.filledWith(found) })

private fun CatalogRow.filledWith(found: Map<String, CardArt>): CatalogRow {
    val filled = items.map { it.filledWith(found[it.artKey]) }
    return if (filled.indices.all { filled[it] === items[it] }) this else copy(items = filled)
}

private fun HomeTab.admits(type: ContentType): Boolean = this.type == null || this.type == type

/** The rows this tab shows, in the add-ons' order. */
internal fun HomeRows.rowsFor(tab: HomeTab, uis: RowUis = RowUis()): List<RowUi> =
    uis.of(rows.filter { tab.admits(it.source.catalog.type) })

/** "No answer from Cinemeta · Popular movies" for each catalog of this tab that failed to refresh. */
internal fun HomeRows.noticesFor(tab: HomeTab): ImmutableList<String> =
    failures
        .filter { tab.admits(it.source.catalog.type) }
        .map { "No answer from ${it.source.addonName} · ${it.source.heading}" }
        .toImmutableList()

internal fun List<ContinueCardModel>.admitted(tab: HomeTab): List<ContinueCardModel> = filter { tab.admits(it.type) }

/** What the switched-on add-ons give Home to work from. */
internal enum class AddonSet {
    /** None is installed. */
    None,

    /** Some are, but none declares a catalog: a stream add-on alone. */
    WithoutCatalogs,

    /** At least one declares a catalog. */
    WithCatalogs,
}

internal fun List<Addon>.addonSet(): AddonSet =
    when {
        isEmpty() -> AddonSet.None
        none { it.manifest.catalogs.isNotEmpty() } -> AddonSet.WithoutCatalogs
        else -> AddonSet.WithCatalogs
    }

/**
 * What Home shows from what has arrived. [set] and [rows] are null until their first answer, which is Loading. Rows
 * still being fetched with nothing to show yet is Loading too; nothing to show and nothing coming is Empty, or Offline
 * when the reason is that the device has no connection, or [HomeContent.NoCatalogs] when no add-on has a catalog to
 * ask. [add] is how adding Cinemeta from that screen is going.
 */
internal fun contentOf(
    tab: HomeTab,
    set: AddonSet?,
    rows: HomeRows?,
    cards: List<ContinueCardModel>?,
    add: CinemetaAdd = CinemetaAdd.Idle,
    uis: RowUis = RowUis(),
): HomeContent =
    when {
        set == AddonSet.None -> HomeContent.NoAddons
        set == null || rows == null || cards == null -> HomeContent.Loading
        else -> loadedOrEmpty(tab, rows, cards, set, add, uis)
    }

private fun loadedOrEmpty(
    tab: HomeTab,
    rows: HomeRows,
    cards: List<ContinueCardModel>,
    set: AddonSet,
    add: CinemetaAdd,
    uis: RowUis,
): HomeContent {
    val shownRows = rows.rowsFor(tab, uis)
    val shownCards = cards.admitted(tab)
    val notices = rows.noticesFor(tab)
    return when {
        shownRows.isNotEmpty() || shownCards.isNotEmpty() ->
            HomeContent.Loaded(
                shownCards.toImmutableList(),
                shownRows.toImmutableList(),
                notices,
                rows.isRefreshing,
                rows.isOffline,
            )
        rows.isOffline -> HomeContent.Offline
        rows.isRefreshing -> HomeContent.Loading
        set == AddonSet.WithoutCatalogs -> HomeContent.NoCatalogs(add)
        else -> HomeContent.Empty(notices)
    }
}
