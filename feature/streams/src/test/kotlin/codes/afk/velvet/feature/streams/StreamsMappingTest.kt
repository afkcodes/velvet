package codes.afk.velvet.feature.streams

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.core.ui.fileSizeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamsMappingTest {
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val torrentio = addon("Torrentio")

    private fun ok(addon: Addon, vararg streams: Stream) = AddonResponse(addon, Outcome.Success(streams.toList()))

    private fun failed(addon: Addon, error: DomainError = DomainError.Timeout) =
        AddonResponse(addon, Outcome.Failure(error))

    private fun results(
        vararg answered: AddonResponse<List<Stream>>,
        pending: List<Addon> = emptyList(),
        details: SearchDetails = SearchDetails.NotConfigured,
    ) = StreamResults(AddonResponses(answered.toList(), pending), details)

    private fun Stream.described(text: String) = copy(description = text)

    private fun Stream.sized(bytes: Long) = copy(hints = hints.copy(videoSize = bytes))

    private fun Stream.fromSource(source: StreamSource) = copy(source = source)

    private fun loaded(view: StreamsView) = view.content as StreamsContent.Loaded

    @Test
    fun `before anything answers the list is loading`() {
        assertEquals(StreamsContent.Loading, streamsView(null).content)
        assertEquals(StreamsContent.Loading, streamsView(results(pending = listOf(aio, torrentio))).content)
    }

    @Test
    fun `an add-on's answer is a section as soon as it arrives, while the others are still being asked`() {
        val view = streamsView(results(ok(aio, stream("4K"), stream("1080p")), pending = listOf(torrentio)))

        val content = loaded(view)
        assertEquals(listOf("AIOStreams"), content.sections.map { it.addonName })
        assertEquals(listOf("4K", "1080p"), content.sections.single().rows.map { it.title })
        assertTrue(content.isSearching)
        assertTrue(content.notices.isEmpty())
    }

    @Test
    fun `sections keep the order the add-ons answered in, AIOStreams first`() {
        val view = streamsView(results(ok(aio, stream("A")), ok(torrentio, stream("B"))))

        assertEquals(listOf("AIOStreams", "Torrentio"), loaded(view).sections.map { it.addonName })
        assertEquals(false, loaded(view).isSearching)
    }

    @Test
    fun `an add-on that did not answer is a notice and the others stay`() {
        val view = streamsView(results(ok(aio, stream("A")), failed(torrentio)))

        val content = loaded(view)
        assertEquals(listOf("AIOStreams"), content.sections.map { it.addonName })
        assertEquals(listOf("No answer from Torrentio"), content.notices)
    }

    @Test
    fun `an add-on that answered with nothing has no section and no notice`() {
        val view = streamsView(results(ok(aio, stream("A")), ok(torrentio)))

        assertEquals(listOf("AIOStreams"), loaded(view).sections.map { it.addonName })
        assertTrue(loaded(view).notices.isEmpty())
    }

    @Test
    fun `when everything has answered and every add-on failed the list failed`() {
        val view = streamsView(results(failed(aio), failed(torrentio, DomainError.Network)))

        val content = view.content as StreamsContent.Failed
        assertEquals(listOf("No answer from AIOStreams", "No answer from Torrentio"), content.notices)
    }

    @Test
    fun `when everything has answered and nothing was found the list is empty`() {
        val view = streamsView(results(ok(aio), failed(torrentio)))

        val content = view.content as StreamsContent.Empty
        assertEquals(listOf("No answer from Torrentio"), content.notices)
    }

    @Test
    fun `with no add-on to ask the list is empty`() {
        assertTrue(streamsView(results()).content is StreamsContent.Empty)
    }

    @Test
    fun `a failure while others are still asked is not yet the end`() {
        val view = streamsView(results(failed(aio), pending = listOf(torrentio)))

        assertEquals(StreamsContent.Loading, view.content)
    }

    @Test
    fun `only links the player can open are listed`() {
        val view =
            streamsView(
                results(
                    ok(
                        aio,
                        stream("Direct"),
                        stream("Torrent").fromSource(StreamSource.Torrent("abc", null, emptyList())),
                        stream("Browser").fromSource(StreamSource.External("https://example.net/watch")),
                        stream("Trailer").fromSource(StreamSource.YouTube("xyz")),
                    )
                )
            )

        assertEquals(listOf("Direct"), loaded(view).sections.single().rows.map { it.title })
    }

    @Test
    fun `a row says what the add-on said about it, in at most three lines`() {
        val text = "Dune.2024.2160p.mkv\n💾 78.4 GB\n📺 DV | HDR10\n🔊 TrueHD Atmos\nfifth"
        val row = loaded(streamsView(results(ok(aio, stream("[TB+] AIOStreams 4K").described(text))))).rows()[0]

        assertEquals("[TB+] AIOStreams 4K", row.title)
        assertEquals(listOf("Dune.2024.2160p.mkv", "💾 78.4 GB", "📺 DV | HDR10"), row.lines)
    }

    @Test
    fun `a stream with no name is called by its file`() {
        val unnamed = stream().copy(name = null, hints = stream().hints.copy(filename = "Dune.mkv"))

        val row = loaded(streamsView(results(ok(aio, unnamed)))).rows()[0]

        assertEquals("Dune.mkv", row.title)
    }

    @Test
    fun `the size comes from the stream's hints`() {
        val row = loaded(streamsView(results(ok(aio, stream("A").sized(84_183_982_080))))).rows()[0]

        assertEquals(FileSize("84.2", "GB"), row.size)
    }

    @Test
    fun `sizes are in gigabytes from one gigabyte up and megabytes below`() {
        assertEquals(FileSize("1.0", "GB"), fileSizeOf(1_000_000_000))
        assertEquals(FileSize("372", "MB"), fileSizeOf(372_000_000))
        assertNull(fileSizeOf(null))
        assertNull(fileSizeOf(0))
    }

    @Test
    fun `the Search API's details are joined to the release by its link and shown as badges`() {
        val link = "https://cdn.example.net/token/dune.mkv"
        val release = stream("AIOStreams", url = link)
        val detail =
            searchResult("Dune.mkv")
                .copy(
                    source = StreamSource.Url(link),
                    resolution = "2160p",
                    encode = "HEVC",
                    visualTags = listOf("DV", "HDR10"),
                    audioTags = listOf("TrueHD", "Atmos"),
                    sizeBytes = 78_400_000_000,
                    cached = true,
                    service = "torbox",
                    indexer = "ThePirateBay",
                    releaseGroup = "GRP",
                )

        val view = streamsView(results(ok(aio, release), details = SearchDetails.Loaded(listOf(detail))))

        val row = loaded(view).rows()[0]
        assertEquals(listOf("2160p", "DV", "HDR10", "TrueHD", "Atmos", "HEVC"), row.badges)
        assertEquals(FileSize("78.4", "GB"), row.size)
        assertEquals(ReleaseStatus.Ready, row.status)
        assertEquals("Torbox · ThePirateBay · GRP", row.source)
    }

    @Test
    fun `a release that is not cached says so`() {
        val link = "https://cdn.example.net/token/a.mkv"
        val detail = searchResult().copy(source = StreamSource.Url(link), cached = false)

        val view =
            streamsView(results(ok(aio, stream("A", url = link)), details = SearchDetails.Loaded(listOf(detail))))

        assertEquals(ReleaseStatus.NotCached, loaded(view).rows()[0].status)
    }

    @Test
    fun `details join by file name when the links differ`() {
        val hints = stream().hints.copy(filename = "Same.mkv")
        val release = stream("A").copy(hints = hints)
        val detail = searchResult("Same.mkv").copy(source = StreamSource.Url("https://other.example.net/x"))

        val view = streamsView(results(ok(aio, release), details = SearchDetails.Loaded(listOf(detail))))

        assertEquals(listOf("2160p"), loaded(view).rows()[0].badges)
    }

    @Test
    fun `other add-ons' releases are not matched against AIOStreams' details`() {
        val link = "https://cdn.example.net/token/a.mkv"
        val detail = searchResult().copy(source = StreamSource.Url(link), cached = true)

        val view =
            streamsView(results(ok(torrentio, stream("A", url = link)), details = SearchDetails.Loaded(listOf(detail))))

        val row = loaded(view).rows()[0]
        assertTrue(row.badges.isEmpty())
        assertNull(row.status)
    }

    @Test
    fun `a failed Search API leaves the rows as the add-on described them`() {
        val view = streamsView(results(ok(aio, stream("A")), details = SearchDetails.Failed(DomainError.Timeout)))

        val row = loaded(view).rows()[0]
        assertTrue(row.badges.isEmpty())
        assertNull(row.status)
    }

    @Test
    fun `every playable row can be found again by its key, and the keys carry no link`() {
        val view = streamsView(results(ok(aio, stream("A", url = "https://cdn.example.net/secret/a.mkv"), stream("B"))))

        val keys = loaded(view).rows().map { it.key }
        assertEquals(2, keys.toSet().size)
        assertEquals(keys.toSet(), view.playable.keys)
        assertTrue(keys.none { it.contains("secret") || it.contains("cdn.example.net") })
    }

    @Test
    fun `hints header values are never part of a row`() {
        val hints =
            StreamHints(null, null, null, null, mapOf("Authorization" to "Bearer secret"), emptyMap(), emptyList())
        val view = streamsView(results(ok(aio, stream("A").copy(hints = hints))))

        assertTrue(!loaded(view).rows()[0].toString().contains("secret"))
    }

    private fun StreamsContent.Loaded.rows(): List<StreamRowUi> = sections.flatMap { it.rows }

    private fun titles(quality: PreferredQuality, vararg streams: Stream) =
        loaded(streamsView(results(ok(torrentio, *streams)), quality)).sections.single().rows.map { it.title }

    @Test
    fun `with no preferred quality the add-on's order stands`() {
        assertEquals(
            listOf("720p", "4K", "1080p"),
            titles(PreferredQuality.Best, stream("720p"), stream("4K"), stream("1080p")),
        )
    }

    @Test
    fun `the preferred quality comes first, then the nearest below, then the higher ones`() {
        val streams = arrayOf(stream("4K"), stream("720p"), stream("1080p"), stream("480p"), stream("Mystery"))

        assertEquals(listOf("1080p", "720p", "480p", "4K", "Mystery"), titles(PreferredQuality.FullHd, *streams))
        assertEquals(listOf("4K", "1080p", "720p", "480p", "Mystery"), titles(PreferredQuality.Uhd, *streams))
        assertEquals(listOf("720p", "480p", "1080p", "4K", "Mystery"), titles(PreferredQuality.Hd, *streams))
    }

    @Test
    fun `streams of the same quality keep the add-on's order`() {
        assertEquals(
            listOf("1080p b", "1080p a", "4K"),
            titles(PreferredQuality.FullHd, stream("4K"), stream("1080p b"), stream("1080p a")),
        )
    }

    @Test
    fun `the Search API's resolution counts when the stream's own text says nothing`() {
        val plain = stream("Release A", url = "https://cdn.example.net/a.mkv")
        val known = stream("Release B", url = "https://cdn.example.net/b.mkv")
        val detail = searchResult().copy(source = known.source, resolution = "2160p")
        val view =
            streamsView(
                StreamResults(
                    AddonResponses(listOf(ok(aio, plain, known)), emptyList()),
                    SearchDetails.Loaded(listOf(detail)),
                ),
                PreferredQuality.Uhd,
            )

        assertEquals(listOf("Release B", "Release A"), loaded(view).sections.single().rows.map { it.title })
    }
}
