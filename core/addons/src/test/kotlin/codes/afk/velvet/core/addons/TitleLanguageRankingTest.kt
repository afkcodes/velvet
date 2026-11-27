package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A title watched in a language of the viewer's own picking (a show watched in Hindi) starts with a release in it:
 * within releases equally ready and playable, before the preferred quality, and never past readiness.
 */
class TitleLanguageRankingTest {
    private val aio = addon("aiostreams", isAiostreams = true)
    private val torrentio = addon("torrentio")
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun release(name: String) =
        Stream(StreamSource.Url("https://cdn.example.net/${name.hashCode()}.mkv"), name, null, emptyList(), hints)

    private fun ok(addon: Addon, vararg streams: Stream) = AddonResponse(addon, Outcome.Success(streams.toList()))

    private fun names(
        vararg answers: AddonResponse<List<Stream>>,
        titleLanguage: String?,
        quality: PreferredQuality = PreferredQuality.Best,
    ) =
        rankReleases(answers.toList(), emptyList(), Viewing(quality, titleLanguage = titleLanguage), PlaysEverything)
            .map { it.stream.name }

    @Test
    fun `a show watched in Hindi starts with a Hindi 1080p before an unnamed 2160p as ready, whatever the quality`() {
        val listed = ok(torrentio, release("[RD+] Show.S01E02.2160p.WEB-DL"), release("[RD+] Show.S01E02.1080p.Hindi"))

        for (quality in listOf(PreferredQuality.Best, PreferredQuality.Uhd)) {
            assertEquals(
                listOf("[RD+] Show.S01E02.1080p.Hindi", "[RD+] Show.S01E02.2160p.WEB-DL"),
                names(listed, titleLanguage = "hin", quality = quality),
            )
            assertEquals(
                listOf("[RD+] Show.S01E02.2160p.WEB-DL", "[RD+] Show.S01E02.1080p.Hindi"),
                names(listed, titleLanguage = null, quality = quality),
            )
        }
    }

    @Test
    fun `a Hindi release that may need a download stays below a ready unnamed one and keeps its place`() {
        // The add-on plays through TorBox (its first release is ready there), so a release it says nothing of may be
        // one
        // the service must download first: only the add-on's order says.
        val listed =
            ok(
                aio,
                release("[TB+] Show.S01E02.720p"),
                release("Show.S01E02.2160p.WEB-DL"),
                release("Show.S01E02.1080p.Hindi"),
            )

        assertEquals(
            listOf("[TB+] Show.S01E02.720p", "Show.S01E02.2160p.WEB-DL", "Show.S01E02.1080p.Hindi"),
            names(listed, titleLanguage = "hin"),
        )
    }

    @Test
    fun `the language never moves a release across readiness or playability`() {
        val listed = ok(torrentio, release("[RD+] Show.S01E02.2160p"), release("[RD download] Show.S01E02.1080p.Hindi"))

        assertEquals(
            listOf("[RD+] Show.S01E02.2160p", "[RD download] Show.S01E02.1080p.Hindi"),
            names(listed, titleLanguage = "hin"),
        )
    }

    @Test
    fun `the releases that name the language keep the add-ons' order among themselves, and so do the rest`() {
        val listed =
            ok(
                torrentio,
                release("[RD+] A.2160p"),
                release("[RD+] B.720p.Hindi"),
                release("[RD+] C.1080p"),
                release("[RD+] D.2160p.HIN"),
            )

        assertEquals(
            listOf("[RD+] B.720p.Hindi", "[RD+] D.2160p.HIN", "[RD+] A.2160p", "[RD+] C.1080p"),
            names(listed, titleLanguage = "hin"),
        )
    }

    @Test
    fun `a release is found by the language's English name, its three-letter codes and its flag, given either way`() {
        for (code in listOf("hi", "hin", "HIN")) {
            val hindi = checkNotNull(SpokenLanguage.of(code))
            assertTrue(hindi.isNamedIn("Show.S01E02.1080p.Hindi.DDP5.1"))
            assertTrue(hindi.isNamedIn("Show S01E02 1080p HIN AAC"))
            assertTrue(hindi.isNamedIn("Show 1080p\n🇬🇧 / 🇮🇳"))
            // A bare two-letter code is also hearing-impaired; "MULTi" and another language name none of it.
            assertFalse(hindi.isNamedIn("Show.S01E02.1080p.HI.WEB-DL"))
            assertFalse(hindi.isNamedIn("Show.S01E02.1080p.MULTi"))
            assertFalse(hindi.isNamedIn("Show.S01E02.1080p.English"))
        }
        val french = checkNotNull(SpokenLanguage.of("fra"))
        assertTrue(french.isNamedIn("Film.2024.1080p.FRE.BluRay"))
        assertTrue(french.isNamedIn("Film.2024.1080p.French"))
        // A language the release-name reading doesn't list is still found by its own name and code.
        val marathi = checkNotNull(SpokenLanguage.of("mar"))
        assertTrue(marathi.isNamedIn("Show.S01E02.1080p.Marathi.WEB-DL"))
        assertTrue(marathi.isNamedIn("Show.S01E02.1080p.MAR.AAC"))
        assertNull(SpokenLanguage.of("xyz"))
    }
}
