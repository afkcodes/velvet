package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Which releases may be opened before the viewer plays them (to get their start ready): opening a link a debrid service
 * must download first makes it start fetching the torrent, so only one known ready, or one from an add-on that plays
 * without such a service, ever is.
 */
class OpensWithoutFetchingTest {
    private val torrentio = addon("torrentio")
    private val plain = addon("plain")
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun stream(name: String): Stream =
        Stream(StreamSource.Url("https://cdn.example.net/${name.hashCode()}.mkv"), name, null, emptyList(), hints)

    private fun opens(vararg answers: Pair<codes.afk.velvet.core.model.Addon, List<Stream>>): Map<String?, Boolean> =
        rankReleases(
                answers.map { (addon, streams) -> AddonResponse(addon, Outcome.Success(streams)) },
                emptyList(),
                Viewing(),
                PlaysEverything,
            )
            .associate { it.stream.name to it.opensWithoutFetching }

    @Test
    fun `a release known ready opens without fetching`() {
        assertEquals(mapOf("[TB+] Torrentio 4K" to true), opens(torrentio to listOf(stream("[TB+] Torrentio 4K"))))
    }

    @Test
    fun `one a service must download first never does`() {
        assertEquals(
            mapOf("[TB download] Torrentio 4K" to false),
            opens(torrentio to listOf(stream("[TB download] Torrentio 4K"))),
        )
    }

    @Test
    fun `one nothing signs, from an add-on that plays through a debrid service, never does`() {
        val found = opens(torrentio to listOf(stream("[TB+] Torrentio 4K"), stream("Torrentio 1080p")))

        assertEquals(mapOf("[TB+] Torrentio 4K" to true, "Torrentio 1080p" to false), found)
    }

    @Test
    fun `one nothing signs, from an add-on that plays without a debrid service, does`() {
        assertEquals(mapOf("Plain 1080p" to true), opens(plain to listOf(stream("Plain 1080p"))))
    }
}
