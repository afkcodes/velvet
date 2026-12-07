package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.addons.Viewing
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.ranked
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.ui.FileSize
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceFilterUi
import codes.afk.velvet.core.ui.sources.SourceStall
import codes.afk.velvet.core.ui.sources.SourceStatus
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.key
import codes.afk.velvet.core.ui.sources.serviceName
import kotlin.time.Duration.Companion.minutes
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The list of sources: filters, rows and their states, and the one Play picks. */
class SourcesMappingTest {
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val torrentio = addon("Torrentio")

    private val remux =
        release(
            "[RD+] AIOStreams 4K",
            "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.TrueHD.7.1.Atmos.mkv\n💾 78.9 GB",
        )
    private val web =
        release("[RD+] AIOStreams 4K", "Dune.Part.Two.2024.2160p.MA.WEB-DL.DV.HDR10P.DDP5.1.Atmos.H.265\n💾 26.4 GB")
    private val hd =
        release("[RD+] AIOStreams 1080p", "Dune.Part.Two.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264\n💾 9.8 GB")
    private val slow =
        release("[RD download] Torrentio\n1080p", "Dune.Part.Two.2024.1080p.BluRay.x264.DTS-HD.MA.5.1\n💾 14.2 GB")
    private val small = release("[RD+] Torrentio\n720p", "Dune.Part.Two.2024.720p.WEB-DL.x264.AAC\n💾 2.1 GB")

    private fun sources(results: StreamResults?, quality: PreferredQuality = PreferredQuality.Best) =
        VideoSources(
            "tt1",
            results,
            results?.ranked(Viewing(quality), FakePlaybackCapabilities()).orEmpty(),
            summary = null,
        )

    private fun found(results: StreamResults, filter: SourceFilter = SourceFilter.All) =
        sourcesContentOf(sources(results), filter) as SourcesContent.Found

    private val everything = results(answered(aio, remux, web, hd), answered(torrentio, slow, small))

    @Test
    fun `nothing has answered yet, or nothing playable while others are still asked, is searching`() {
        assertEquals(SourcesContent.Searching, sourcesContentOf(null, SourceFilter.All))
        assertEquals(SourcesContent.Searching, sourcesContentOf(sources(null), SourceFilter.All))
        assertEquals(
            SourcesContent.Searching,
            sourcesContentOf(sources(results(answered(aio), pending = listOf(torrentio))), SourceFilter.All),
        )
    }

    @Test
    fun `the rows are every playable release best first, ready ones before the not cached`() {
        val content = found(everything)

        assertEquals(5, content.found)
        assertEquals(
            listOf(
                "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.TrueHD.7.1.Atmos",
                "Dune.Part.Two.2024.2160p.MA.WEB-DL.DV.HDR10P.DDP5.1.Atmos.H.265",
                "Dune.Part.Two.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264",
                "Dune.Part.Two.2024.720p.WEB-DL.x264.AAC",
                "Dune.Part.Two.2024.1080p.BluRay.x264.DTS-HD.MA.5.1",
            ),
            content.rows.map { it.name },
        )
        assertFalse(content.isSearching)
    }

    @Test
    fun `Play picks the first row, which is the first ranked release, and only that one`() {
        val ranked = everything.ranked(Viewing(PreferredQuality.FullHd), FakePlaybackCapabilities())
        val content =
            sourcesContentOf(sources(everything, PreferredQuality.FullHd), SourceFilter.All) as SourcesContent.Found

        assertEquals(listOf(true, false, false, false, false), content.rows.map { it.isPick })
        assertEquals(ranked.first().key, content.rows.first().key)
        assertEquals("Dune.Part.Two.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264", content.rows.first().name)
    }

    @Test
    fun `a row says what the release offers, its size, its file and where it plays from`() {
        val rows = found(everything).rows
        val first = rows.first()
        val last = rows.last()

        assertEquals(listOf("4K", "Dolby Vision", "Atmos"), first.badges)
        assertEquals(FileSize("78.9", "GB"), first.size)
        assertEquals(SourceStatus.Ready, first.status)
        assertEquals("RealDebrid", first.via)
        assertEquals(listOf("1080p", "5.1"), last.badges)
        assertEquals(SourceStatus.NotCached, last.status)
        assertEquals("Torrentio", last.via)
    }

    @Test
    fun `what Play picks says what it is in a line and how it was made, and no other row does`() {
        val rows = found(everything).rows
        val pick = rows.first()

        assertEquals(listOf("2160p", "Dolby Vision", "Atmos"), pick.pickLine)
        assertEquals("REMUX", pick.made)
        assertTrue(rows.drop(1).all { it.pickLine.isEmpty() && it.made == null })
    }

    @Test
    fun `the Search API names the service of a ready release, and a release nothing describes says its add-on`() {
        val link = "https://cdn.example.net/fake/plain.mkv"
        val plain = release("AIOStreams", url = link)
        val detail = searchResult().copy(source = StreamSource.Url(link), cached = true, service = "torbox")

        val ready = found(results(answered(aio, plain), details = SearchDetails.Loaded(listOf(detail)))).rows.single()
        val unknown = found(results(answered(torrentio, release("Torrentio\n4k")))).rows.single()

        assertEquals("TorBox", ready.via)
        assertEquals(SourceStatus.Unknown, unknown.status)
        assertEquals("Torrentio", unknown.via)
    }

    @Test
    fun `filters are All and each resolution offered, with their counts`() {
        val filters = found(everything).filters

        assertEquals(listOf("All", "4K", "1080p", "720p"), filters.map { it.label })
        assertEquals(listOf(5, 2, 2, 1), filters.map { it.count })
        assertEquals(listOf(true, false, false, false), filters.map { it.selected })
    }

    @Test
    fun `a filter shows its rows, keeping the pick marked where it is`() {
        val content = found(everything, SourceFilter.Only(Resolution.FullHd))

        assertEquals(
            listOf(
                "Dune.Part.Two.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264",
                "Dune.Part.Two.2024.1080p.BluRay.x264.DTS-HD.MA.5.1",
            ),
            content.rows.map { it.name },
        )
        assertEquals(listOf(false, false), content.rows.map { it.isPick })
        assertEquals(5, content.found)
        assertEquals(listOf(false, false, true, false), content.filters.map { it.selected })
    }

    @Test
    fun `with a single resolution there are no filters, as they would only repeat the list`() {
        val content = found(results(answered(aio, remux, web)))

        assertEquals(emptyList<SourceFilterUi>(), content.filters)
        assertEquals(2, content.rows.size)
    }

    @Test
    fun `a filter whose resolution is no longer offered shows everything`() {
        val content = found(everything, SourceFilter.Only(Resolution.Sd))

        assertEquals(5, content.rows.size)
        assertTrue(content.filters.first().selected)
    }

    @Test
    fun `an add-on that did not answer is a notice beside the others' rows`() {
        val content = found(results(answered(aio, remux), failed(torrentio), pending = listOf(addon("Comet"))))

        assertEquals(listOf("No answer from Torrentio"), content.notices)
        assertTrue(content.isSearching)
    }

    @Test
    fun `everyone answered with nothing playable is none found, and everyone failing is failed`() {
        val torrent = release("Torrent").copy(source = StreamSource.Torrent("abc", null, emptyList()))

        assertEquals(
            SourcesContent.NoneFound(persistentListOf("No answer from Torrentio")),
            sourcesContentOf(sources(results(answered(aio, torrent), failed(torrentio))), SourceFilter.All),
        )
        assertEquals(
            SourcesContent.Failed(persistentListOf("No answer from AIOStreams", "No answer from Torrentio")),
            sourcesContentOf(sources(results(failed(aio), failed(torrentio))), SourceFilter.All),
        )
        assertEquals(
            SourcesContent.NoneFound(persistentListOf()),
            sourcesContentOf(sources(results()), SourceFilter.All),
        )
    }

    @Test
    fun `no row carries a link or an add-on's address`() {
        val content = found(everything)

        val text = content.toString()
        assertFalse(text.contains("cdn.example.net"))
        assertFalse(text.contains("example.net"))
        assertTrue(content.rows.all { it.key.matches(Regex("[0-9a-f]{64}/\\d+")) })
    }

    @Test
    fun `a release that needs more than the connection gives says it may stall, with both`() {
        // Dune: Part Two runs 166 minutes; the connection sustains 25 Mb/s. The remux needs about 63.
        val viewing = Viewing(speedBps = 25_000_000, runtime = 166.minutes)
        val ranked = everything.ranked(viewing, FakePlaybackCapabilities())
        val content =
            sourcesContentOf(VideoSources("tt1", everything, ranked, null, viewing.speedBps), SourceFilter.All)
                as SourcesContent.Found
        val stalls = content.rows.associate { it.name to it.stall }

        assertEquals(
            SourceStall(needsMbps = 63, givesMbps = 25),
            stalls["Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR10.TrueHD.7.1.Atmos"],
        )
        assertNull(stalls["Dune.Part.Two.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264"])
        assertNull(stalls["Dune.Part.Two.2024.720p.WEB-DL.x264.AAC"])
    }

    @Test
    fun `a release within the speed but without its headroom is ranked after, and says nothing`() {
        // The WEB-DL needs about 21 Mb/s: over the 18.75 a release may need of 25 to fit, under the 25 itself.
        val viewing = Viewing(speedBps = 25_000_000, runtime = 166.minutes)
        val ranked = everything.ranked(viewing, FakePlaybackCapabilities())
        val content =
            sourcesContentOf(VideoSources("tt1", everything, ranked, null, viewing.speedBps), SourceFilter.All)
                as SourcesContent.Found
        val web = content.rows.single { it.name == "Dune.Part.Two.2024.2160p.MA.WEB-DL.DV.HDR10P.DDP5.1.Atmos.H.265" }

        assertNull(web.stall)
        assertEquals("Dune.Part.Two.2024.1080p.MA.WEB-DL.DDP5.1.Atmos.H.264", content.rows.first().name)
    }

    @Test
    fun `with the connection's speed unknown no release says it may stall`() {
        val ranked = everything.ranked(Viewing(runtime = 166.minutes), FakePlaybackCapabilities())
        val content = sourcesContentOf(VideoSources("tt1", everything, ranked, null), SourceFilter.All)

        assertTrue((content as SourcesContent.Found).rows.all { it.stall == null })
    }

    @Test
    fun `services are written as their makers write them`() {
        assertEquals("RealDebrid", serviceName("realdebrid"))
        assertEquals("Easynews", serviceName("EasyNews"))
        assertEquals("Newservice", serviceName("newservice"))
    }
}
