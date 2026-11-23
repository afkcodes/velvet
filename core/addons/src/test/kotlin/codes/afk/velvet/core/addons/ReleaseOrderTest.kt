package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Test

/** The preferred quality first, then the nearest below, then the higher ones; the add-on's order within each. */
class ReleaseOrderTest {
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun release(name: String) =
        Stream(StreamSource.Url("https://cdn.example.net/$name.mkv"), name, null, emptyList(), hints)

    private val noDetails: (Stream) -> SearchResult? = { null }

    private fun names(quality: PreferredQuality, vararg names: String) =
        names.map(::release).preferring(quality, noDetails).map { it.name }

    @Test
    fun `with no preferred quality the order stands`() {
        assertEquals(listOf("720p", "4K", "1080p"), names(PreferredQuality.Best, "720p", "4K", "1080p"))
    }

    @Test
    fun `the preferred quality comes first, then the nearest below, then the higher ones, then the unknown`() {
        val all = arrayOf("4K", "720p", "1080p", "480p", "Mystery")

        assertEquals(listOf("1080p", "720p", "480p", "4K", "Mystery"), names(PreferredQuality.FullHd, *all))
        assertEquals(listOf("4K", "1080p", "720p", "480p", "Mystery"), names(PreferredQuality.Uhd, *all))
        assertEquals(listOf("720p", "480p", "1080p", "4K", "Mystery"), names(PreferredQuality.Hd, *all))
    }

    @Test
    fun `releases at the same distance keep their order`() {
        assertEquals(listOf("1080p b", "1080p a", "4K"), names(PreferredQuality.FullHd, "4K", "1080p b", "1080p a"))
    }

    @Test
    fun `the Search API's resolution counts when the text says nothing`() {
        val plain = release("Release A")
        val known = release("Release B")
        val detail =
            SearchResult(
                known.source,
                null,
                null,
                "2160p",
                null,
                null,
                emptyList(),
                emptyList(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
            )

        val ordered = listOf(plain, known).preferring(PreferredQuality.Uhd) { if (it == known) detail else null }

        assertEquals(listOf("Release B", "Release A"), ordered.map { it.name })
        assertEquals(0, distanceFrom(PreferredQuality.Uhd, known, detail))
        assertEquals(0, distanceFrom(PreferredQuality.Best, plain, null))
        assertEquals(Int.MAX_VALUE, distanceFrom(PreferredQuality.Uhd, plain, null))
    }
}
