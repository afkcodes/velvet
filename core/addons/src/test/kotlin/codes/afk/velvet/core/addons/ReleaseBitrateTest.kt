package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a release asks of the connection: its size over the runtime, against the speed the connection sustains. */
class ReleaseBitrateTest {
    @Test
    fun `runtimes are read as add-ons write them`() {
        assertEquals(109.minutes, runtimeOf("109 min"))
        assertEquals(49.minutes, runtimeOf("49 min"))
        assertEquals(2.hours + 3.minutes, runtimeOf("2h 3min"))
        assertEquals(1.hours + 49.minutes, runtimeOf("1 hr 49 min"))
        assertEquals(90.minutes, runtimeOf("1h30m"))
        assertEquals(2.hours, runtimeOf("2 hours"))
        assertEquals(90.minutes, runtimeOf("90"))
    }

    @Test
    fun `a runtime that is missing, zero or not a length is unknown`() {
        assertNull(runtimeOf(null))
        assertNull(runtimeOf(""))
        assertNull(runtimeOf("0 min"))
        assertNull(runtimeOf("N/A"))
        assertNull(runtimeOf("2014-2019"))
    }

    @Test
    fun `a bitrate is the size over the runtime, in bits per second`() {
        // Obsession's UHD remux: 55.46 GB over 109 minutes is about 68 Mb/s.
        assertEquals(67_840_979L, bitrateOf(55_460_000_000, 109.minutes))
        assertNull(bitrateOf(null, 109.minutes))
        assertNull(bitrateOf(55_460_000_000, null))
        assertNull(bitrateOf(0, 109.minutes))
    }

    @Test
    fun `a release fits when it needs at most three quarters of the speed, and the unknown fits`() {
        assertTrue(fitsConnection(18_750_000, 25_000_000))
        assertFalse(fitsConnection(18_750_001, 25_000_000))
        assertFalse(fitsConnection(67_840_979, 25_000_000))
        assertTrue(fitsConnection(null, 25_000_000))
        assertTrue(fitsConnection(67_840_979, null))
    }

    @Test
    fun `a release's bitrate is the Search API's, else its size over the runtime`() {
        val hints = StreamHints(null, null, 55_460_000_000, null, emptyMap(), emptyMap(), emptyList())
        val stream = Stream(StreamSource.Url("https://cdn.example.net/remux.mkv"), "Remux", null, emptyList(), hints)
        val detail =
            SearchResult(
                stream.source,
                null,
                null,
                null,
                null,
                null,
                emptyList(),
                emptyList(),
                null,
                null,
                60_000_000,
                null,
                null,
                null,
                null,
            )

        assertEquals(67_840_979L, releaseOf(addon("torrentio"), 0, stream, null, 109.minutes).bitrateBps)
        assertEquals(60_000_000L, releaseOf(addon("aiostreams"), 0, stream, detail, 109.minutes).bitrateBps)
        assertNull(releaseOf(addon("torrentio"), 0, stream, null).bitrateBps)
    }
}
