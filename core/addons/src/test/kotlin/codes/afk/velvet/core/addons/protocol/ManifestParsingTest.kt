package codes.afk.velvet.core.addons.protocol

import codes.afk.velvet.core.addons.manifestFrom
import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.ResourceSupport
import org.junit.Assert.assertEquals
import org.junit.Test

class ManifestParsingTest {
    private val movieAndSeries = listOf(ContentType.Movie, ContentType.Series)

    @Test
    fun `reads a recorded Cinemeta manifest where resources are plain strings`() {
        val manifest = manifestFrom("cinemeta-manifest.json")

        assertEquals("com.linvo.cinemeta", manifest.id)
        assertEquals("Cinemeta", manifest.name)
        assertEquals(movieAndSeries, manifest.types)
        assertEquals(
            listOf(
                ResourceSupport(ResourceKind.Catalog, movieAndSeries, listOf("tt")),
                ResourceSupport(ResourceKind.Meta, movieAndSeries, listOf("tt")),
            ),
            manifest.resources,
        )
    }

    @Test
    fun `reads catalogs with their extras`() {
        val popularMovies = manifestFrom("cinemeta-manifest.json").catalogs.first()

        assertEquals(ContentType.Movie, popularMovies.type)
        assertEquals("top", popularMovies.id)
        assertEquals("Popular", popularMovies.name)
        assertEquals(listOf("genre", "search", "skip"), popularMovies.extras.map { it.name })
        assertEquals(
            CatalogExtra(name = "search", isRequired = false, options = emptyList()),
            popularMovies.extras.single { it.name == "search" },
        )
        assertEquals(19, popularMovies.extras.first { it.name == "genre" }.options.size)
    }

    @Test
    fun `a manifest without behavior hints has none set`() {
        assertEquals(
            AddonBehaviorHints(configurable = false, configurationRequired = false),
            manifestFrom("cinemeta-manifest.json").behaviorHints,
        )
    }

    @Test
    fun `resources written as objects keep their own types and id prefixes`() {
        val manifest = manifestFrom("aiostreams-manifest.json")

        assertEquals(
            ResourceSupport(ResourceKind.Stream, movieAndSeries, listOf("tt", "tmdb:", "kitsu:")),
            manifest.resources.first { it.kind == ResourceKind.Stream },
        )
    }

    @Test
    fun `a string resource inherits the manifest types and has no id prefixes when the manifest has none`() {
        val manifest = manifestFrom("aiostreams-manifest.json")
        val anime = listOf(ContentType.Movie, ContentType.Series, ContentType("anime"))

        assertEquals(
            ResourceSupport(ResourceKind.Catalog, movieAndSeries, emptyList()),
            manifest.resources.first { it.kind == ResourceKind.Catalog },
        )
        assertEquals(
            ResourceSupport(ResourceKind.Subtitles, anime, emptyList()),
            manifest.resources.first { it.kind == ResourceKind.Subtitles },
        )
    }

    @Test
    fun `both shapes can be mixed in one manifest and unknown resources are dropped`() {
        val manifest = manifestFrom("mixed-resources-manifest.json")

        assertEquals(
            listOf(
                ResourceSupport(ResourceKind.Catalog, movieAndSeries, listOf("tt")),
                ResourceSupport(ResourceKind.Stream, movieAndSeries, listOf("tt")),
                ResourceSupport(ResourceKind.Subtitles, listOf(ContentType.Movie), listOf("tt", "kitsu:")),
                // Overrides the types only, so it inherits the manifest's id prefixes.
                ResourceSupport(ResourceKind.Meta, listOf(ContentType.Series), listOf("tt")),
            ),
            manifest.resources,
        )
    }

    @Test
    fun `reads required extras, options and behavior hints`() {
        val manifest = manifestFrom("aiostreams-manifest.json")
        val search = manifest.catalogs.single { it.id == "aio.search" }

        assertEquals(
            listOf(
                CatalogExtra("search", isRequired = true, options = emptyList()),
                CatalogExtra("genre", isRequired = false, options = listOf("Drama", "Comedy")),
            ),
            search.extras,
        )
        assertEquals(AddonBehaviorHints(configurable = true, configurationRequired = false), manifest.behaviorHints)
    }

    @Test
    fun `a catalog without extras has an empty list`() {
        val plain = manifestFrom("mixed-resources-manifest.json").catalogs.single()

        assertEquals(emptyList<CatalogExtra>(), plain.extras)
    }

    @Test
    fun `reads Torrentio's recorded manifest, types the app does not know included`() {
        val manifest = manifestFrom("torrentio-manifest.json")
        val types = listOf("movie", "series", "anime", "other").map(::ContentType)

        assertEquals("Torrentio", manifest.name)
        assertEquals(types, manifest.types)
        assertEquals(
            listOf(
                ResourceSupport(
                    ResourceKind.Stream,
                    listOf("movie", "series", "anime").map(::ContentType),
                    listOf("tt", "kitsu"),
                )
            ),
            manifest.resources,
        )
        assertEquals(emptyList<CatalogExtra>(), manifest.catalogs.flatMap { it.extras })
        assertEquals(AddonBehaviorHints(configurable = true, configurationRequired = false), manifest.behaviorHints)
    }
}
