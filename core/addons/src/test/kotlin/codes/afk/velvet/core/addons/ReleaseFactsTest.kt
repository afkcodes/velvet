package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.SearchResponseDto
import codes.afk.velvet.core.addons.protocol.StreamsResponseDto
import codes.afk.velvet.core.addons.protocol.toModel
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.network.velvetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What a release row says besides its quality, from the Search API or the add-ons' own conventions. */
class ReleaseFactsTest {
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun release(
        name: String? = null,
        description: String? = null,
        filename: String? = null,
        size: Long? = null,
    ) =
        Stream(
            StreamSource.Url("https://cdn.example.net/fake-token/Secret.Name.mkv"),
            name,
            description,
            emptyList(),
            hints.copy(filename = filename, videoSize = size),
        )

    private fun streams(name: String) =
        velvetJson.decodeFromString(StreamsResponseDto.serializer(), fixture(name)).toModel()

    private val searched: List<SearchResult> =
        velvetJson
            .decodeFromString(SearchResponseDto.serializer(), fixture("aiostreams-search.json"))
            .data!!
            .results
            .map {
                it.toModel()
            }

    private fun detail(cached: Boolean? = null, service: String? = null, size: Long? = null, filename: String? = null) =
        searched.first().copy(cached = cached, service = service, sizeBytes = size, filename = filename)

    @Test
    fun `the Search API says whether a release is ready and where`() {
        val aio = streams("aiostreams-streams.json").first()

        assertEquals(
            ReleaseAvailability(cached = true, service = "torbox"),
            availabilityOf(aio, searched.detailsOf(aio)),
        )
    }

    @Test
    fun `without the Search API the cache tag in the name says it`() {
        val torrentio = streams("torrentio-streams.json").last()

        assertEquals(ReleaseAvailability(true, "realdebrid"), availabilityOf(torrentio, null))
        assertEquals(ReleaseAvailability(true, "torbox"), availabilityOf(release("[TB+] AIOStreams 4K"), null))
        assertEquals(
            ReleaseAvailability(false, "realdebrid"),
            availabilityOf(release("[RD download] Torrentio\n4k"), null),
        )
        assertEquals(ReleaseAvailability(true, "alldebrid"), availabilityOf(release("[AD⚡] Comet 4K"), null))
        assertEquals(ReleaseAvailability(false, "torbox"), availabilityOf(release("[TB⏳] Comet 1080p"), null))
        assertEquals(ReleaseAvailability(false, "premiumize"), availabilityOf(release("[PM⬇️] Comet 1080p"), null))
        assertEquals(ReleaseAvailability(true, "easynews"), availabilityOf(release("[EN+] AIOStreams 1080p"), null))
    }

    @Test
    fun `every layout AIOStreams ships says whether TorBox has the file`() {
        val ready = ReleaseAvailability(cached = true, service = "torbox")
        val fetch = ReleaseAvailability(cached = false, service = "torbox")
        val expected =
            listOf(
                ready, // Torrentio: [TB+]
                fetch, // Torrentio: [TB download]
                ready, // TorBox: (Instant TB)
                fetch, // TorBox: (TB), without "Instant"
                ready, // TorBox, in the viewer's library: (Your Media)  (Instant TB)
                ready, // Google Drive, the default: [TB⚡]
                fetch, // Google Drive: [TB⏳]
                ready, // Light Google Drive, in the library: [TB☁️⚡]
                fetch, // Light Google Drive, in the library and still fetching: [TB☁️⏳]
                ReleaseAvailability(cached = true, service = null), // Minimalistic Google Drive: 🎫
                ReleaseAvailability(cached = false, service = null), // Minimalistic Google Drive: 🎟️
                ready, // Prism, in the description: ⚡Ready (TB)
                fetch, // Prism: ❌ Not Ready (TB)
                ReleaseAvailability(cached = true, service = null), // Tamtaro: ⚡ after the resolution
                ReleaseAvailability(cached = false, service = null), // Tamtaro: ⏳
                ReleaseAvailability.Unknown, // any layout, a torrent with no service: [P2P]
            )

        assertEquals(expected, streams("aiostreams-formatted-streams.json").map { availabilityOf(it, null) })
    }

    @Test
    fun `the debrid add-ons' own conventions say whether the service has the file`() {
        val expected =
            listOf(
                ReleaseAvailability(true, "torbox"), // Torrentio: [TB+]
                ReleaseAvailability(false, "torbox"), // Torrentio: [TB download]
                ReleaseAvailability(true, "realdebrid"), // KnightCrawler: [RD+]
                ReleaseAvailability(true, "torbox"), // Comet: [TB⚡]
                ReleaseAvailability(false, "torbox"), // Comet: [TB⬇️]
                ReleaseAvailability(true, "torbox"), // MediaFusion: 🧲 TRB ⚡️
                ReleaseAvailability(false, "torbox"), // MediaFusion: 🧲 TRB ⏳
                ReleaseAvailability(true, "torbox"), // StremThru Torz: ⚡️ [TB]
                ReleaseAvailability(false, "torbox"), // StremThru Torz: [TB], no sign
                ReleaseAvailability(true, "torbox"), // Jackettio: [TB+]
                ReleaseAvailability(false, "torbox"), // Jackettio: [TB], no sign
                ReleaseAvailability(true, "torbox"), // Sootio: [TB+]
                ReleaseAvailability(true, "easydebrid"), // Debridio: [ED ⚡]
                ReleaseAvailability(false, "realdebrid"), // Peerflix: [RD download]
                ReleaseAvailability(null, "offcloud"), // Orion: 🚀 is its sign, and AIOStreams' for 1080p
                ReleaseAvailability(null, "easynews"), // Easynews+: the "+" is the add-on's name
            )

        assertEquals(expected, streams("debrid-addons-streams.json").map { availabilityOf(it, null) })
    }

    @Test
    fun `a sign counts with or without brackets, beside a code or a name, in either case and either emoji style`() {
        assertEquals(ReleaseAvailability(true, "torbox"), availabilityOf(release("[TB⚡️] Comet 4K"), null))
        assertEquals(ReleaseAvailability(false, "realdebrid"), availabilityOf(release("[RD ⬇] Comet"), null))
        assertEquals(ReleaseAvailability(true, "torbox"), availabilityOf(release("TorBox ⚡ 1080p"), null))
        assertEquals(ReleaseAvailability(false, "torbox"), availabilityOf(release("Torbox Uncached\n1080p"), null))
        assertEquals(ReleaseAvailability(true, "realdebrid"), availabilityOf(release("Real-Debrid Cached 4K"), null))
        assertEquals(ReleaseAvailability(false, "alldebrid"), availabilityOf(release("Addon (not cached AD)"), null))
        assertEquals(
            ReleaseAvailability(true, "torbox"),
            availabilityOf(release("Addon 4K", "Movie.2024.2160p.WEB\n⚡ INSTANT [TB]"), null),
        )
    }

    @Test
    fun `nothing that can be part of a release's name says anything`() {
        // A film called Instant Family, a bracketed language, terabytes, a WEB-DL and words beside no service.
        val title = "Instant.Family.2018.1080p.WEB-DL.[EN].Download.Ready.mkv\n💾 1.2 TB"

        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release("Addon 1080p", title), null))
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release("Already (2018) 1080p"), null))
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release("Addon\n🚀 FHD"), null))
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release("Addon ☁️ 1080p"), null))
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release("Addon 4K", "Movie ⚡ 2160p"), null))
    }

    @Test
    fun `a service named without a sign is known, and what it holds is not`() {
        assertEquals(ReleaseAvailability(null, "torbox"), availabilityOf(release("TorBox\n4K"), null))
        assertEquals(ReleaseAvailability(null, "torbox"), availabilityOf(release("Addon", "Cached on TorBox"), null))
    }

    @Test
    fun `a code alone in a tag in the name is not ready, as add-ons that sign the ready ones leave the rest bare`() {
        assertEquals(ReleaseAvailability(false, "realdebrid"), availabilityOf(release("[RD] Addon 4K"), null))
        assertEquals(ReleaseAvailability(false, "torbox"), availabilityOf(release("Addon (TB) (1080p)"), null))
        assertEquals(ReleaseAvailability(true, "torbox"), availabilityOf(release("Addon (TB) ⚡ 1080p"), null))
    }

    @Test
    fun `signs that disagree say nothing`() {
        assertEquals(ReleaseAvailability(null, null), availabilityOf(release("Addon ⚡ ⏳ 4K"), null))
    }

    @Test
    fun `a tag with a code nobody knows, or no tag, says nothing`() {
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release("[XX+] Somewhere"), null))
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release("Torrentio\n4k DV"), null))
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(release(null), null))
    }

    @Test
    fun `the Search API wins over the tag, and the tag fills what it leaves out`() {
        val tagged = release("[RD+] Torrentio")

        assertEquals(
            ReleaseAvailability(false, "torbox"),
            availabilityOf(tagged, detail(cached = false, service = "TorBox")),
        )
        assertEquals(ReleaseAvailability(true, "realdebrid"), availabilityOf(tagged, detail()))
    }

    @Test
    fun `the size is the Search API's, else the hint's, else the one written in the text`() {
        assertEquals(78_400_000_000, sizeOf(release(size = 5), detail(size = 78_400_000_000)))
        assertEquals(84_183_982_080, sizeOf(streams("aiostreams-streams.json").first(), null))
        assertEquals(24_600_000_000, sizeOf(streams("torrentio-streams.json").first(), null))
        assertEquals(372_000_000L, sizeOf(release(description = "Movie\n💾 372 MB ⚙️ 1337x"), null))
        assertEquals(2_147_483_648, sizeOf(release(description = "2 GiB"), null))
        assertEquals(1_500_000_000L, sizeOf(release(name = "Addon 1,5 GB"), null))
    }

    @Test
    fun `sizes in GB, MB and TB are read from a description as add-ons write them`() {
        val remux =
            "Obsession.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi[Ben The Men].mkv\n👤 295 💾 55.46 GB ⚙️ TorrentGalaxy"

        assertEquals(55_460_000_000, sizeOf(release(description = remux), null))
        assertEquals(980_000_000L, sizeOf(release(description = "Obsession 2025 1080p WEBRip\n💾 980 MB"), null))
        assertEquals(1_200_000_000_000, sizeOf(release(description = "Complete.Series.2160p\n💾 1.2 TB"), null))
    }

    @Test
    fun `a size glued to other letters or a rate per second is not a size`() {
        assertNull(sizeOf(release(description = "55.46 GBps"), null))
        assertNull(sizeOf(release(description = "980 MB/s"), null))
        assertNull(sizeOf(release(description = "1.2TBX"), null))
        assertNull(sizeOf(release(description = "v1.2 TB"), null))
    }

    @Test
    fun `a bitrate, a number in a word or no number is not a size`() {
        assertNull(sizeOf(release(description = "12 Mbps"), null))
        assertNull(sizeOf(release(description = "10 Mb/s 5.1 DDP"), null))
        assertNull(sizeOf(release(description = "x264GB"), null))
        assertNull(sizeOf(release(description = "Dune.2024.2160p.mkv"), null))
        assertNull(sizeOf(release(size = 0), null))
    }

    @Test
    fun `the release's name is its file's name without the extension`() {
        val aio = streams("aiostreams-streams.json").first()
        val torrentio = streams("torrentio-streams.json").first()

        assertEquals("Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR.TrueHD.Atmos.7.1-GRP", releaseNameOf(aio, null))
        assertEquals("Dune.Part.Two.2024.2160p.WEB-DL.DV.HDR", releaseNameOf(torrentio, null))
        assertEquals("From.The.Api", releaseNameOf(aio, detail(filename = "From.The.Api.mp4")))
    }

    @Test
    fun `without a file name the description's first line is the release's name, never the add-on's label`() {
        assertEquals(
            "Movie.2024.1080p.WEB",
            releaseNameOf(release("[TB+] AIOStreams", "\n Movie.2024.1080p.WEB \n💾 1 GB"), null),
        )
        assertNull(releaseNameOf(release("[TB+] AIOStreams 4K"), null))
    }

    @Test
    fun `nothing is ever read from the link`() {
        val bare = release()

        assertNull(releaseNameOf(bare, null))
        assertNull(sizeOf(bare, null))
        assertEquals(ReleaseAvailability.Unknown, availabilityOf(bare, null))
    }

    @Test
    fun `one release's quality is each part it names, and never captions`() {
        val aio = streams("aiostreams-streams.json").first()

        assertEquals(
            QualitySummary(Resolution.Uhd, DynamicRange.DolbyVision, AudioFormat.Atmos, captions = false),
            qualityOf(aio, null),
        )
        assertEquals(QualitySummary(null, null, null, captions = false), qualityOf(release("Plain"), null))
    }
}
