package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import org.junit.Assert.assertEquals
import org.junit.Test

class RoutingTest {
    private val cinemeta = addon(manifestFrom("cinemeta-manifest.json"))
    private val aiostreams = addon(manifestFrom("aiostreams-manifest.json"), isAiostreams = true)
    private val mixed = addon(manifestFrom("mixed-resources-manifest.json"))
    private val all = listOf(cinemeta, aiostreams, mixed)

    private fun ids(resource: ResourceKind, type: ContentType, id: String, addons: List<Addon> = all) =
        addons.serving(resource, type, id).map { it.manifest.id }

    @Test
    fun `an add-on is eligible only for resources it lists`() {
        assertEquals(
            listOf("aiostreams.example.test.fake0000", "mixed.example.test"),
            ids(ResourceKind.Stream, ContentType.Movie, "tt1160419"),
        )
        assertEquals(listOf("com.linvo.cinemeta"), ids(ResourceKind.Meta, ContentType.Movie, "tt1160419"))
    }

    @Test
    fun `plain string resources use the manifest types and id prefixes`() {
        // mixed lists `stream` as a string: types movie and series, prefix tt.
        assertEquals(
            listOf("mixed.example.test"),
            ids(ResourceKind.Stream, ContentType.Series, "tt0903747:1:1", listOf(mixed)),
        )
        assertEquals(emptyList<String>(), ids(ResourceKind.Stream, ContentType.Movie, "kitsu:1", listOf(mixed)))
        assertEquals(emptyList<String>(), ids(ResourceKind.Stream, ContentType("anime"), "tt1", listOf(mixed)))
    }

    @Test
    fun `object resources use their own types and id prefixes over the manifest`() {
        // aiostreams' manifest also declares anime, but its stream resource is movie and series only.
        assertEquals(emptyList<String>(), ids(ResourceKind.Stream, ContentType("anime"), "tt1", listOf(aiostreams)))
        assertEquals(1, ids(ResourceKind.Stream, ContentType.Series, "kitsu:7442:1", listOf(aiostreams)).size)
        assertEquals(1, ids(ResourceKind.Stream, ContentType.Movie, "tmdb:603", listOf(aiostreams)).size)
        assertEquals(emptyList<String>(), ids(ResourceKind.Stream, ContentType.Movie, "yt:abc", listOf(aiostreams)))
    }

    @Test
    fun `idPrefixes decide by prefix, not substring`() {
        assertEquals(emptyList<String>(), ids(ResourceKind.Meta, ContentType.Movie, "xtt1160419", listOf(cinemeta)))
        assertEquals(1, ids(ResourceKind.Meta, ContentType.Movie, "tt1160419", listOf(cinemeta)).size)
    }

    @Test
    fun `an add-on without id prefixes serves any id`() {
        // aiostreams' subtitles resource is a string and the manifest has no idPrefixes.
        assertEquals(1, ids(ResourceKind.Subtitles, ContentType("anime"), "anything:42", listOf(aiostreams)).size)
    }

    @Test
    fun `an object resource that overrides types only keeps the manifest prefixes`() {
        assertEquals(1, ids(ResourceKind.Meta, ContentType.Series, "tt1", listOf(mixed)).size)
        assertEquals(0, ids(ResourceKind.Meta, ContentType.Movie, "tt1", listOf(mixed)).size)
    }

    @Test
    fun `the user's order is kept`() {
        val first = addon("first")
        val second = addon("second")
        val third = addon("third")

        assertEquals(
            listOf("third", "first", "second"),
            ids(ResourceKind.Stream, ContentType.Movie, "tt1", listOf(third, first, second)),
        )
    }

    @Test
    fun `an add-on that declares no types serves nothing`() {
        val untyped = addon("untyped", types = emptyList())

        assertEquals(emptyList<String>(), ids(ResourceKind.Stream, ContentType.Movie, "tt1", listOf(untyped)))
    }
}
