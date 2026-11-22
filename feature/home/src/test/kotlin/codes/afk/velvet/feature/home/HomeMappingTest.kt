package codes.afk.velvet.feature.home

import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.addon
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMappingTest {
    private val key = addon("Cinemeta").key

    private fun heading(name: String, type: ContentType) =
        CatalogSource(CatalogKey(key, type, "top"), "Cinemeta", name).heading

    @Test
    fun `a catalog named only for its ranking gets its type's noun`() {
        assertEquals("Popular movies", heading("Popular", ContentType.Movie))
        assertEquals("Popular series", heading("Popular", ContentType.Series))
        assertEquals("Featured movies", heading("Featured", ContentType.Movie))
    }

    @Test
    fun `a name that already says its type is left alone`() {
        assertEquals("Popular movies", heading("Popular movies", ContentType.Movie))
        assertEquals("Top Movie Picks", heading("Top Movie Picks", ContentType.Movie))
        assertEquals("New series", heading("New series", ContentType.Series))
        assertEquals("Popular series", heading("Popular series", ContentType.Series))
    }

    @Test
    fun `other types are named by their protocol name`() {
        assertEquals("Popular tv", heading("Popular", ContentType("tv")))
        assertEquals("Live channel", heading("Live", ContentType("channel")))
        assertEquals("Live channel", heading("Live channel", ContentType("channel")))
    }

    @Test
    fun `two catalogs with one name become two different rows`() {
        assertEquals(
            listOf("Popular movies", "Popular series"),
            listOf(heading("Popular", ContentType.Movie), heading("Popular", ContentType.Series)),
        )
    }
}
