package codes.afk.velvet.feature.home

import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.addon
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeMappingTest {
    private val key = addon("Cinemeta").key

    private fun heading(name: String, type: ContentType) =
        CatalogSource(CatalogKey(key, type, "top"), "Cinemeta", name).heading

    @Test
    fun `badges say the best of each part in order, then CC`() {
        val best = QualitySummary(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos, captions = true)
        val next = QualitySummary(Resolution.FullHd, DynamicRange.Hdr10Plus, AudioFormat.Surround71, captions = false)

        assertEquals(listOf("4K", "Dolby Vision", "Atmos", "CC"), badgesOf(best))
        assertEquals(listOf("1080p", "HDR10+", "7.1"), badgesOf(next))
        assertEquals(
            listOf("HDR10", "5.1"),
            badgesOf(QualitySummary(null, DynamicRange.Hdr10, AudioFormat.Surround51, captions = false)),
        )
    }

    @Test
    fun `nothing known, or a resolution below 1080p, has no badge`() {
        assertEquals(emptyList<String>(), badgesOf(null))
        assertEquals(emptyList<String>(), badgesOf(QualitySummary(Resolution.Hd, null, null, captions = false)))
        assertEquals(emptyList<String>(), badgesOf(QualitySummary(Resolution.Sd, null, null, captions = false)))
        assertEquals(listOf("CC"), badgesOf(QualitySummary(null, null, null, captions = true)))
    }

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
