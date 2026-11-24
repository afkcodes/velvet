package codes.afk.velvet.core.model

/** What an add-on declares about itself in its `manifest.json`, with both shapes of `resources` resolved. */
public data class AddonManifest(
    val id: String,
    val name: String,
    val version: String,
    val description: String?,
    val logo: String?,
    val types: List<ContentType>,
    val resources: List<ResourceSupport>,
    val catalogs: List<CatalogDefinition>,
    val behaviorHints: AddonBehaviorHints,
)

private const val AIOSTREAMS_ID_MARK = "aiostreams"

/**
 * Whether the manifest is an AIOStreams add-on's. AIOStreams publishes `id` as its configured `ADDON_ID`
 * (`com.aiostreams.viren070` by default, `aiostreams.viren070.com` in older releases) plus a suffix for the user's
 * configuration, so every instance that keeps the default carries "aiostreams" in it. The `name` can be set by the user
 * and tells nothing. An instance whose operator changed `ADDON_ID` is not recognised: mark it by hand.
 */
public fun AddonManifest.looksLikeAiostreams(): Boolean = id.contains(AIOSTREAMS_ID_MARK, ignoreCase = true)

/** What the add-on can serve, once each, in the order its manifest lists them: the one reading of "what it offers". */
public fun AddonManifest.offeredKinds(): List<ResourceKind> = resources.map { it.kind }.distinct()

/** Whether the add-on serves [kind] for titles of [type]. */
public fun AddonManifest.serves(kind: ResourceKind, type: ContentType): Boolean = resources.any {
    it.kind == kind && type in it.types
}

/** The resources an add-on can serve, as the protocol names them. Resources we don't use are dropped on parsing. */
public enum class ResourceKind {
    Catalog,
    Meta,
    Stream,
    Subtitles,
}

/**
 * One resource an add-on serves and for which titles. A resource that the manifest wrote as a plain string inherits the
 * manifest's `types` and `idPrefixes`; one written as an object may override them. Either way the result is resolved
 * here, so routing never has to look at the manifest again. Empty [idPrefixes] means any id.
 */
public data class ResourceSupport(val kind: ResourceKind, val types: List<ContentType>, val idPrefixes: List<String>)

/** A catalog the add-on offers: a row source for one content type, optionally with extra arguments. */
public data class CatalogDefinition(
    val type: ContentType,
    val id: String,
    val name: String,
    val extras: List<CatalogExtra>,
)

/** An extra argument a catalog accepts, such as `search`, `genre` or `skip`. Empty [options] means free text. */
public data class CatalogExtra(val name: String, val isRequired: Boolean, val options: List<String>)

/** The manifest's `behaviorHints` that matter to the app. */
public data class AddonBehaviorHints(val configurable: Boolean, val configurationRequired: Boolean)
