package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.MetaPreview

/**
 * What an add-on's search catalogs said: the [titles] of those that answered, and the [missed] catalogs that failed or
 * took too long, which a search can ask again. A catalog with no match answered; it is not missed.
 */
public data class SearchAnswer(val titles: List<MetaPreview>, val missed: List<CatalogDefinition>)
