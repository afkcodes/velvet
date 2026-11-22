package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Test

class StreamFilterTest {
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())
    private val other = addon("torrents", ResourceKind.Stream)
    private val aiostreams = addon("aio", ResourceKind.Stream, isAiostreams = true)

    private fun stream(source: StreamSource) = Stream(source, name = null, description = null, emptyList(), hints)

    private val url = stream(StreamSource.Url("https://cdn.example.org/a.mkv"))
    private val torrent = stream(StreamSource.Torrent("a".repeat(40), null, emptyList()))
    private val external = stream(StreamSource.External("https://www.example.org/watch"))
    private val youtube = stream(StreamSource.YouTube("Way9Dexny3w"))

    @Test
    fun `playable url streams are always shown`() {
        assertEquals(listOf(url), listOf(url).shownFrom(other))
        assertEquals(listOf(url), listOf(url).shownFrom(aiostreams))
    }

    @Test
    fun `raw torrents from other add-ons are hidden`() {
        assertEquals(listOf(url), listOf(torrent, url).shownFrom(other))
    }

    @Test
    fun `raw torrents from AIOStreams are shown`() {
        assertEquals(listOf(torrent, url), listOf(torrent, url).shownFrom(aiostreams))
    }

    @Test
    fun `external links are shown so they can be opened elsewhere`() {
        assertEquals(listOf(external), listOf(external).shownFrom(other))
    }

    @Test
    fun `youtube streams cannot be played and are hidden`() {
        assertEquals(emptyList<Stream>(), listOf(youtube).shownFrom(aiostreams))
    }

    @Test
    fun `the add-on's order is kept`() {
        assertEquals(listOf(external, url, torrent), listOf(external, youtube, url, torrent).shownFrom(aiostreams))
    }
}
