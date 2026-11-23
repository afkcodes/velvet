package codes.afk.velvet.feature.home

import codes.afk.velvet.core.data.CardSubject
import codes.afk.velvet.core.data.CatalogRow
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle
import codes.afk.velvet.core.ui.ContinueCardModel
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

/** The card subject of a continue-watching card: the title it is about, on the Continue Watching row. */
internal fun ContinueCardModel.toSubject(): CardSubject =
    CardSubject(WatchedTitle(titleId, type, name, poster = null), inContinue = true)

private fun CatalogRow.toUi(): RowUi =
    RowUi(
        key = source.rowKey,
        heading = source.heading,
        source = source.addonName,
        titles = items.toImmutableList(),
        canLoadMore = canLoadMore,
        catalog = source.catalog,
    )

private fun HomeTab.admits(type: ContentType): Boolean = this.type == null || this.type == type

/** The rows this tab shows, in the add-ons' order. */
internal fun HomeRows.rowsFor(tab: HomeTab): List<RowUi> =
    rows.filter { tab.admits(it.source.catalog.type) }.map { it.toUi() }

/** "No answer from Cinemeta · Popular movies" for each catalog of this tab that failed to refresh. */
internal fun HomeRows.noticesFor(tab: HomeTab): ImmutableList<String> =
    failures
        .filter { tab.admits(it.source.catalog.type) }
        .map { "No answer from ${it.source.addonName} · ${it.source.heading}" }
        .toImmutableList()

internal fun List<ContinueCardModel>.admitted(tab: HomeTab): List<ContinueCardModel> = filter { tab.admits(it.type) }

/**
 * What Home shows from what has arrived. [noAddons] and [rows] are null until their first answer, which is Loading.
 * Rows still being fetched with nothing to show yet is Loading too; nothing to show and nothing coming is Empty, or
 * Offline when the reason is that the device has no connection.
 */
internal fun contentOf(
    tab: HomeTab,
    noAddons: Boolean?,
    rows: HomeRows?,
    cards: List<ContinueCardModel>?,
): HomeContent =
    when {
        noAddons == true -> HomeContent.NoAddons
        noAddons == null || rows == null || cards == null -> HomeContent.Loading
        else -> loadedOrEmpty(tab, rows, cards)
    }

private fun loadedOrEmpty(tab: HomeTab, rows: HomeRows, cards: List<ContinueCardModel>): HomeContent {
    val shownRows = rows.rowsFor(tab)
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
        else -> HomeContent.Empty(notices)
    }
}
