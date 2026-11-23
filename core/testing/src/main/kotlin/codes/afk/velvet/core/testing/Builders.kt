package codes.afk.velvet.core.testing

import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.ResourceSupport
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.model.WatchedTitle
import java.time.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

// Small builders with fake data: every value here is invented, so nothing in a test or a screenshot is a real
// add-on link, host or credential. Pass only what the test is about.

/** A manifest URL on an invented host; different [name]s give different URLs (and so different add-on keys). */
public fun addonUrl(name: String = "addon"): AddonUrl =
    checkNotNull(AddonUrl.parse("https://$name.example.net/fake-config/manifest.json"))

/** A manifest with the given resources and one catalog per [catalogs] pair of (id, extras). */
public fun manifest(
    name: String = "Addon",
    resources: List<ResourceKind> = listOf(ResourceKind.Catalog, ResourceKind.Meta, ResourceKind.Stream),
    types: List<ContentType> = listOf(ContentType.Movie, ContentType.Series),
    idPrefixes: List<String> = listOf("tt"),
    catalogs: List<CatalogDefinition> = emptyList(),
): AddonManifest =
    AddonManifest(
        id = "org.example.$name",
        name = name,
        version = "1.0.0",
        description = null,
        logo = null,
        types = types,
        resources = resources.map { ResourceSupport(it, types, idPrefixes) },
        catalogs = catalogs,
        behaviorHints = AddonBehaviorHints(configurable = false, configurationRequired = false),
    )

/**
 * A catalog that pages with `skip` unless [pages] is false; [requiredExtra] makes it one that can't be fetched bare;
 * [genres] are the options of its `genre` extra, which is [genreRequired] or not.
 */
public fun catalogDefinition(
    id: String = "top",
    name: String = "Popular",
    type: ContentType = ContentType.Movie,
    pages: Boolean = true,
    requiredExtra: String? = null,
    genres: List<String> = emptyList(),
    genreRequired: Boolean = false,
): CatalogDefinition =
    CatalogDefinition(
        type = type,
        id = id,
        name = name,
        extras =
            buildList {
                if (pages) add(CatalogExtra("skip", isRequired = false, options = emptyList()))
                if (requiredExtra != null) add(CatalogExtra(requiredExtra, isRequired = true, options = emptyList()))
                if (genres.isNotEmpty()) add(CatalogExtra("genre", isRequired = genreRequired, options = genres))
            },
    )

public fun addon(
    name: String = "Addon",
    manifest: AddonManifest = manifest(name),
    isAiostreams: Boolean = false,
    isEnabled: Boolean = true,
): Addon = Addon(addonUrl(name.lowercase()), manifest, isAiostreams, isEnabled)

public fun metaPreview(
    id: String = "tt1",
    name: String = "Title $id",
    type: ContentType = ContentType.Movie,
): MetaPreview =
    MetaPreview(
        id = id,
        type = type,
        name = name,
        poster = "https://img.example.net/$id.jpg",
        releaseInfo = "2024",
        imdbRating = 7.5,
        genres = listOf("Drama"),
    )

public fun metaDetail(
    id: String = "tt1",
    name: String = "Title $id",
    type: ContentType = ContentType.Movie,
): MetaDetail =
    MetaDetail(
        id = id,
        type = type,
        name = name,
        poster = "https://img.example.net/$id.jpg",
        background = null,
        logo = null,
        description = "About $name",
        releaseInfo = "2024",
        runtime = "120 min",
        released = null,
        imdbRating = 7.5,
        genres = listOf("Drama"),
        cast = emptyList(),
        directors = emptyList(),
        videos = emptyList(),
    )

public fun watchedTitle(id: String = "tt1", type: ContentType = ContentType.Movie): WatchedTitle =
    WatchedTitle(id = id, type = type, name = "Title $id", poster = "https://img.example.net/$id.jpg")

public fun watchProgress(
    videoId: String = "tt1",
    title: WatchedTitle = watchedTitle(videoId.substringBefore(':')),
    position: Duration = 10.minutes,
    duration: Duration = 100.minutes,
    updatedAt: Instant = FixedClock.DEFAULT_START,
): WatchProgress = WatchProgress(videoId, title, position, duration, updatedAt)
