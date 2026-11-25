package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.SearchResponseDto
import codes.afk.velvet.core.addons.protocol.StreamsResponseDto
import codes.afk.velvet.core.addons.protocol.toModel
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.ReleaseAvailability
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.VideoCodec
import codes.afk.velvet.core.network.velvetJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The one order of a video's releases: its first is what Play picks. */
class ReleaseRankingTest {
    private val aio = addon("aiostreams", isAiostreams = true)
    private val torrentio = addon("torrentio")
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun release(name: String, source: StreamSource = StreamSource.Url("https://cdn.example.net/$name.mkv")) =
        Stream(source, name, null, emptyList(), hints)

    private fun ok(addon: Addon, vararg streams: Stream) = AddonResponse(addon, Outcome.Success(streams.toList()))

    private fun names(
        vararg answers: AddonResponse<List<Stream>>,
        details: List<SearchResult> = emptyList(),
        quality: PreferredQuality = PreferredQuality.Best,
        device: PlaybackCapabilities = PlaysEverything,
    ) = rankReleases(answers.toList(), details, quality, device).map { it.stream.name }

    private fun fixtureStreams(name: String) =
        velvetJson.decodeFromString(StreamsResponseDto.serializer(), fixture(name)).toModel()

    @Test
    fun `ready to play comes first, then the unknown, then the not cached, each in the add-ons' order`() {
        val ranked =
            names(
                ok(aio, release("[TB download] 4K"), release("Plain 4K"), release("[TB+] 1080p")),
                ok(torrentio, release("[RD+] 720p"), release("[RD download] 4K"), release("Mystery")),
            )

        assertEquals(
            listOf("[TB+] 1080p", "[RD+] 720p", "Plain 4K", "Mystery", "[TB download] 4K", "[RD download] 4K"),
            ranked,
        )
    }

    @Test
    fun `with no preference the add-on's own order stands among the ready ones`() {
        assertEquals(
            listOf("[TB+] 720p", "[TB+] 4K", "[TB+] 1080p"),
            names(ok(aio, release("[TB+] 720p"), release("[TB+] 4K"), release("[TB+] 1080p"))),
        )
    }

    @Test
    fun `the preferred quality orders releases that are equally ready`() {
        val ranked =
            names(
                ok(aio, release("[TB+] 4K"), release("[TB download] 1080p")),
                ok(torrentio, release("[RD+] 720p"), release("[RD+] 1080p")),
                quality = PreferredQuality.FullHd,
            )

        assertEquals(listOf("[RD+] 1080p", "[RD+] 720p", "[TB+] 4K", "[TB download] 1080p"), ranked)
    }

    @Test
    fun `a release that plays as made comes before one that plays reduced, ready or not equally`() {
        val remux = "[RD+] Dune.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos-GRP"
        val webDl = "[RD+] Dune.2021.2160p.WEB-DL.DDP5.1.Atmos.DV.HDR10.H.265-FLUX"

        assertEquals(listOf(webDl, remux), names(ok(aio, release(remux), release(webDl)), device = Phone))
    }

    @Test
    fun `on a device that plays profile 7 the add-ons' order stands`() {
        val remux = "[RD+] Dune.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos-GRP"
        val webDl = "[RD+] Dune.2021.2160p.WEB-DL.DDP5.1.Atmos.DV.HDR10.H.265-FLUX"

        assertEquals(listOf(remux, webDl), names(ok(aio, release(remux), release(webDl)), device = PlaysEverything))
    }

    @Test
    fun `ready to play still comes before how well it plays`() {
        val remux = "[RD+] Dune.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC-GRP"
        val webDl = "[RD download] Dune.2021.2160p.WEB-DL.DV.HDR10.H.265-FLUX"

        assertEquals(listOf(remux, webDl), names(ok(aio, release(remux), release(webDl)), device = Phone))
    }

    @Test
    fun `a release that plays reduced does not beat a taller one, nor a shorter one the add-ons listed after it`() {
        val remux4k = "[RD+] Dune.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC-GRP"
        val web1080 = "[RD+] Dune.2021.1080p.WEB-DL.H.264-FLUX"

        assertEquals(listOf(remux4k, web1080), names(ok(aio, release(remux4k), release(web1080)), device = Phone))
        assertEquals(
            listOf(remux4k, web1080),
            names(ok(aio, release(remux4k), release(web1080)), quality = PreferredQuality.Uhd, device = Phone),
        )
    }

    @Test
    fun `reduced moves behind as made only among releases of its own height, the rest keeps the add-ons' order`() {
        val remux4k = "[RD+] A.2021.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC-GRP"
        val web1080 = "[RD+] B.2021.1080p.WEB-DL.H.264-FLUX"
        val web4k = "[RD+] C.2021.2160p.WEB-DL.DV.HDR10.H.265-FLUX"
        val remux1080 = "[RD+] D.2021.1080p.BluRay.REMUX.DV.HDR.HEVC-GRP"
        val sdr1080 = "[RD+] E.2021.1080p.WEB-DL.H.264-FLUX"

        assertEquals(
            listOf(web4k, web1080, remux4k, sdr1080, remux1080),
            names(
                ok(aio, release(remux4k), release(web1080), release(web4k), release(remux1080), release(sdr1080)),
                device = Phone,
            ),
        )
    }

    @Test
    fun `releases whose height is not said are one group of their own`() {
        val remux = "[RD+] Dune.BluRay.REMUX.DV.HDR.HEVC-GRP"
        val web = "[RD+] Dune.WEB-DL.DV.HDR10.H.265-FLUX"
        val web4k = "[RD+] Dune.2160p.WEB-DL.DV.HDR10.H.265-FLUX"

        assertEquals(listOf(web, remux), names(ok(aio, release(remux), release(web)), device = Phone))
        assertEquals(listOf(remux, web4k), names(ok(aio, release(remux), release(web4k)), device = Phone))
    }

    @Test
    fun `a release that will not play goes last but is still picked when it is all there is`() {
        val noAv1 = FakeDevice(maxHeight = mapOf(VideoCodec.Av1 to 0))
        val av1 = "[RD+] Movie.2160p.WEB-DL.AV1.Opus-GRP"
        val hevc = "[RD+] Movie.1080p.WEB-DL.H.265-GRP"

        assertEquals(listOf(hevc, av1), names(ok(aio, release(av1), release(hevc)), device = noAv1))
        assertEquals(listOf(av1), names(ok(aio, release(av1)), device = noAv1))
    }

    @Test
    fun `only releases that will not play still rank in the add-ons' order`() {
        val noAv1 = FakeDevice(maxHeight = mapOf(VideoCodec.Av1 to 0))
        val first = "[RD+] Movie.2160p.WEB-DL.AV1.Opus-A"
        val second = "[RD+] Movie.1080p.WEB-DL.AV1.Opus-B"

        assertEquals(listOf(first, second), names(ok(aio, release(first), release(second)), device = noAv1))
    }

    @Test
    fun `only links the player can open are releases`() {
        val ranked =
            names(
                ok(
                    aio,
                    release("Torrent", StreamSource.Torrent("abc", null, emptyList())),
                    release("Browser", StreamSource.External("https://example.net/watch")),
                    release("Trailer", StreamSource.YouTube("xyz")),
                    release("Direct"),
                )
            )

        assertEquals(listOf("Direct"), ranked)
    }

    @Test
    fun `an add-on that failed has no releases and hides nobody else's`() {
        val failed = AddonResponse<List<Stream>>(aio, Outcome.Failure(DomainError.Timeout))

        assertEquals(listOf("A"), names(failed, ok(torrentio, release("A"))))
        assertEquals(emptyList<String>(), names())
    }

    @Test
    fun `each release says what it offers, where it starts from and its place in its add-on's answer`() {
        val streams = fixtureStreams("aiostreams-streams.json")
        val details =
            velvetJson
                .decodeFromString(SearchResponseDto.serializer(), fixture("aiostreams-search.json"))
                .data!!
                .results
                .map {
                    it.toModel()
                }

        val ranked =
            rankReleases(
                listOf(AddonResponse(aio, Outcome.Success(streams))),
                details,
                PreferredQuality.Best,
                PlaysEverything,
            )

        val best = ranked.first()
        assertEquals(aio, best.addon)
        assertEquals(0, best.position)
        assertEquals(Resolution.Uhd, best.quality.resolution)
        assertEquals(ReleaseAvailability(cached = true, service = "torbox"), best.availability)
        assertEquals(84_183_982_080, best.sizeBytes)
        assertEquals("Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR.TrueHD.Atmos.7.1-GRP", best.name)
        assertEquals(listOf(0, 1), ranked.map { it.position })
    }

    @Test
    fun `AIOStreams' details describe only its own releases`() {
        val shared = release("Same file", StreamSource.Url("https://cdn.example.net/same.mkv"))
        val detail =
            SearchResult(
                shared.source,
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
                "torbox",
                true,
                null,
            )

        val fromTorrentio =
            rankReleases(listOf(ok(torrentio, shared)), listOf(detail), PreferredQuality.Best, PlaysEverything).single()
        val fromAio =
            rankReleases(listOf(ok(aio, shared)), listOf(detail), PreferredQuality.Best, PlaysEverything).single()

        assertNull(fromTorrentio.availability.cached)
        assertEquals(true, fromAio.availability.cached)
        assertEquals(Resolution.Uhd, fromAio.quality.resolution)
    }

    @Test
    fun `a recorded Torrentio answer ranks its ready release first`() {
        val ranked =
            rankReleases(
                listOf(ok(torrentio, *fixtureStreams("torrentio-streams.json").toTypedArray())),
                emptyList(),
                PreferredQuality.Best,
                PlaysEverything,
            )

        assertEquals(listOf("[RD+] Torrentio\n1080p"), ranked.map { it.stream.name })
        assertEquals(ReleaseAvailability(cached = true, service = "realdebrid"), ranked.single().availability)
        assertEquals(11_200_000_000, ranked.single().sizeBytes)
    }
}
