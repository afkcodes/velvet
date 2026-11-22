package codes.afk.velvet.core.model

/** Names one catalog of one add-on without the add-on's URL: the add-on's [AddonKey], the type and the catalog id. */
public data class CatalogKey(val addon: AddonKey, val type: ContentType, val catalogId: String)
