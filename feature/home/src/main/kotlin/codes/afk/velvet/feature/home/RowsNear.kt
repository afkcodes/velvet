package codes.afk.velvet.feature.home

import codes.afk.velvet.core.model.CatalogKey
import kotlin.math.abs

/** How many rows either side of the viewer's are loaded, so a row is ready before the viewer reaches it. */
internal const val ROWS_NEAR = 2

/**
 * The catalogs of the rows within [ROWS_NEAR] of the rows the viewer is at ([anchors], as [RowItem.key]s; with none,
 * the first row), nearest first: what Home loads and refreshes. A catalog further down waits until the viewer comes
 * near it.
 */
internal fun catalogsNear(content: HomeContent, anchors: Set<String>): List<CatalogKey> {
    val items = (content as? HomeContent.Loaded)?.items ?: return emptyList()
    val at = items.indices.filter { items[it].key in anchors }.ifEmpty { listOf(0) }
    return items.indices
        .map { index -> index to at.minOf { abs(it - index) } }
        .filter { (_, distance) -> distance <= ROWS_NEAR }
        .sortedBy { (_, distance) -> distance }
        .mapNotNull { (index, _) -> (items[index] as? RowItem.Catalog)?.row?.catalog }
}
