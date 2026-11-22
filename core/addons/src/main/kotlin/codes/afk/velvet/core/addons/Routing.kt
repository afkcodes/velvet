package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind

/**
 * The add-ons that can answer a request for [resource] of [type] and [id], in the user's order. An add-on is eligible
 * when it lists the resource for that type and the id starts with one of its id prefixes (or it declares none).
 */
public fun List<Addon>.serving(resource: ResourceKind, type: ContentType, id: String): List<Addon> = filter {
    it.serves(resource, type, id)
}

private fun Addon.serves(resource: ResourceKind, type: ContentType, id: String): Boolean =
    manifest.resources.any { support ->
        support.kind == resource &&
            type in support.types &&
            (support.idPrefixes.isEmpty() || support.idPrefixes.any(id::startsWith))
    }

private const val SEARCH = "search"
private const val SKIP = "skip"

/**
 * The catalogs of this add-on that can answer a text search: movie or series catalogs that accept the `search` extra
 * and need no other extra besides `skip`. A catalog that requires a genre, say, cannot be asked a bare query.
 */
public fun Addon.searchCatalogs(): List<CatalogDefinition> =
    manifest.catalogs.filter { catalog ->
        (catalog.type == ContentType.Movie || catalog.type == ContentType.Series) &&
            catalog.extras.any { it.name == SEARCH } &&
            catalog.extras.none { it.isRequired && it.name != SEARCH && it.name != SKIP }
    }
