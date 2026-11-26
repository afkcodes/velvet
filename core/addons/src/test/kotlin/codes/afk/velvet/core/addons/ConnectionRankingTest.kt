package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The order fitted to the connection's speed: speed only takes candidates away, and what this screen shows of the
 * release Play would have picked is kept. The names are Torrentio's for Obsession (tt37287335, 109 min), as RealDebrid
 * has them ready.
 */
class ConnectionRankingTest {
    private val torrentio = addon("torrentio")
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())
    private val obsession = 109.minutes

    private fun release(name: String, description: String, ready: Boolean = true): Stream =
        Stream(
            StreamSource.Url("https://cdn.example.net/${description.hashCode()}.mkv"),
            "${if (ready) "[RD+]" else "[RD download]"} Torrentio\n$name",
            description,
            emptyList(),
            hints,
        )

    private val remux =
        release(
            "4k DV | HDR",
            "Obsession.2025.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi.TrueH…\n" +
                "Obsession.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi[Ben The Men].mkv\n" +
                "👤 295 💾 55.46 GB ⚙️ TorrentGalaxy\nMulti Audio / 🇬🇧",
        )
    private val webDolbyVision =
        release("4k DV", "Obsession.2025.DV.2160p.WEB.h265-TRB\n👤 12 💾 11.53 GB ⚙️ TorrentGalaxy")
    private val webStandard = release("4k", "Obsession.2025.2160p.WEB.h265-TRB\n👤 1 💾 9.6 GB ⚙️ TorrentGalaxy")
    private val bdRipDolbyVision =
        release(
            "1080p DV | HDR",
            "Обсессия / Obsession (2025) UHD BDRip-HEVC 1080p | HDR | Dolby Vision P8 | D P | HDRezka Studio\n" +
                "👤 17 💾 11.42 GB ⚙️ Rutor\n🇬🇧 / 🇷🇺",
        )
    private val bluRayStandard =
        release(
            "1080p",
            "Obsession 2026 1080p DUAL BluRay x264 EAC3 5 1 Atmos - HdT\n👤 266 💾 8.85 GB ⚙️ ThePirateBay\n" +
                "Dual Audio / 🇬🇧 / 🇹🇷",
        )

    /** The POCO F4: a 1080 × 2400 panel that shows Dolby Vision, and decoders that play up to 4K. */
    private val phone = FakeDevice(screenLines = Resolution.FullHd.height)

    /** A 4K TV that shows Dolby Vision. */
    private val tv = FakeDevice(screenLines = Resolution.Uhd.height)

    private fun ranked(
        vararg streams: Stream,
        device: PlaybackCapabilities,
        speedMbps: Long?,
        runtime: Duration? = obsession,
        quality: PreferredQuality = PreferredQuality.Best,
        languages: List<String> = listOf("eng", "en"),
    ): List<Stream> {
        val viewing = Viewing(quality, languages, speedMbps?.let { it * 1_000_000 }, runtime)
        return rankReleases(
                listOf(AddonResponse(torrentio, Outcome.Success(streams.toList()))),
                emptyList(),
                viewing,
                device,
            )
            .map { it.stream }
    }

    @Test
    fun `on a 1080p phone at 25 Mb·s a 1080p Dolby Vision release beats a standard 1080p one and the remux`() {
        val order = ranked(remux, bluRayStandard, bdRipDolbyVision, device = phone, speedMbps = 25)

        assertEquals(listOf(bdRipDolbyVision, bluRayStandard, remux), order)
    }

    @Test
    fun `on a 4K TV at 25 Mb·s the fitting 2160p WEB with Dolby Vision wins`() {
        val order = ranked(remux, bdRipDolbyVision, webStandard, webDolbyVision, device = tv, speedMbps = 25)

        assertEquals(listOf(webDolbyVision, bdRipDolbyVision, webStandard, remux), order)
    }

    @Test
    fun `with the speed unknown the order is today's`() {
        val listed = arrayOf(remux, bluRayStandard, webStandard, bdRipDolbyVision, webDolbyVision)
        val today =
            rankReleases(listOf(AddonResponse(torrentio, Outcome.Success(listed.toList()))), emptyList(), Viewing(), tv)

        assertEquals(today.map { it.stream }, ranked(*listed, device = tv, speedMbps = null))
        assertEquals(today.map { it.stream }, ranked(*listed, device = phone, speedMbps = null))
        assertEquals(listed.toList(), today.map { it.stream })
    }

    @Test
    fun `with every release fitting the order is today's`() {
        val listed = arrayOf(remux, bluRayStandard, webStandard, bdRipDolbyVision, webDolbyVision)

        assertEquals(listed.toList(), ranked(*listed, device = phone, speedMbps = 200))
        assertEquals(listed.toList(), ranked(*listed, device = tv, speedMbps = 200))
    }

    @Test
    fun `with no runtime no bitrate is known, so nothing moves`() {
        val listed = arrayOf(remux, bluRayStandard, bdRipDolbyVision)

        assertEquals(listed.toList(), ranked(*listed, device = phone, speedMbps = 25, runtime = null))
    }

    @Test
    fun `when nothing fits those under the full speed come first, keeping most of the first, not the smallest`() {
        // At 15 Mb/s a release fits up to 11.25: the remux needs 68, the WEB 14.1, the BDRip 14.0, the SDR WEB 11.7.
        val order = ranked(remux, webStandard, bdRipDolbyVision, webDolbyVision, device = tv, speedMbps = 15)

        assertEquals(listOf(webDolbyVision, bdRipDolbyVision, webStandard, remux), order)
    }

    @Test
    fun `when nothing is under the speed either, the smallest overshoot comes first`() {
        val order = ranked(remux, webDolbyVision, bdRipDolbyVision, device = tv, speedMbps = 10)

        assertEquals(listOf(bdRipDolbyVision, webDolbyVision, remux), order)
    }

    private val webHdr10 = release("4k HDR", "Obsession.2025.HDR.2160p.WEB.h265-TRB\n👤 38 💾 19.3 GB ⚙️ TorrentGalaxy")
    private val webDolbyVisionHdr10Plus =
        release(
            "4k DV | HDR10+",
            "Posedlost / Obsession (2025)[2160p][HDR10+/DV][WEB-DL]\n👤 10 💾 19.6 GB ⚙️ TorrentGalaxy",
        )

    @Test
    fun `when nothing fits a Dolby Vision release far over the speed never beats an HDR10 one just over it`() {
        // At 22 Mb/s: the HDR10 WEB needs 23.6 (7 % over), the remux, the only Dolby Vision one, 68 (three times).
        val order = ranked(remux, webHdr10, device = tv, speedMbps = 22)

        assertEquals(listOf(webHdr10, remux), order)
    }

    @Test
    fun `when nothing fits, within a step of overshoot the release keeping Dolby Vision wins over a nearer one`() {
        // At 22 Mb/s: the HDR10 WEB needs 23.6 (7 % over), the Dolby Vision WEB-DL 24.0 (9 % over): one step.
        val order = ranked(remux, webHdr10, webDolbyVisionHdr10Plus, device = tv, speedMbps = 22)

        assertEquals(listOf(webDolbyVisionHdr10Plus, webHdr10, remux), order)
    }

    @Test
    fun `the first release fitting keeps its place, and those that don't fit go last`() {
        val order = ranked(webDolbyVision, remux, bdRipDolbyVision, device = tv, speedMbps = 25)

        assertEquals(listOf(webDolbyVision, bdRipDolbyVision, remux), order)
    }

    @Test
    fun `speed never moves a release across readiness`() {
        val downloading = release("4k DV", "Obsession.2025.DV.2160p.WEB.h265-TRB\n💾 11.53 GB", ready = false)

        assertEquals(listOf(remux, downloading), ranked(remux, downloading, device = tv, speedMbps = 25))
    }

    @Test
    fun `heights above the screen's count as the screen's, so a phone takes the better encode and a TV the 4K`() {
        val big = release("4k DV | HDR", "Film.2024.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos\n💾 60 GB")
        val starved4k = release("4k DV | HDR", "Film.2024.2160p.WEB-DL.DV.HDR.H265\n💾 9 GB")
        val rich1080 = release("1080p DV | HDR", "Film.2024.1080p.BluRay.DV.HDR.x265\n💾 14 GB")

        assertEquals(listOf(rich1080, starved4k, big), ranked(big, starved4k, rich1080, device = phone, speedMbps = 25))
        assertEquals(listOf(starved4k, rich1080, big), ranked(big, starved4k, rich1080, device = tv, speedMbps = 25))
    }

    @Test
    fun `on a 1080p phone a fitting 1080p comes before a 2160p that shows the same there, on a 4K TV the 2160p`() {
        // At 25 Mb/s both fit and keep Dolby Vision: the WEB (2160p, 14.1 Mb/s) shows the phone 1080 lines, as the
        // BDRip (1080p, 14.0) does, and costs more to decode; the TV shows the WEB's 2160.
        val listed = arrayOf(remux, webDolbyVision, bdRipDolbyVision)

        assertEquals(listOf(bdRipDolbyVision, webDolbyVision, remux), ranked(*listed, device = phone, speedMbps = 25))
        assertEquals(listOf(webDolbyVision, bdRipDolbyVision, remux), ranked(*listed, device = tv, speedMbps = 25))
    }

    @Test
    fun `with every release fitting a 2160p before a 1080p stays first on a phone`() {
        val listed = arrayOf(webDolbyVision, bdRipDolbyVision)

        assertEquals(listed.toList(), ranked(*listed, device = phone, speedMbps = 200))
        assertEquals(listed.toList(), ranked(*listed, device = phone, speedMbps = null))
    }

    @Test
    fun `a fitting release of the first's edition comes before another cut`() {
        val extended = release("4k DV | HDR", "Film.2024.EXTENDED.2160p.UHD.BluRay.REMUX.DV.HDR.TrueHD\n💾 70 GB")
        val theatrical = release("4k DV | HDR", "Film.2024.2160p.WEB-DL.DV.HDR.H265\n💾 12 GB")
        val extendedWeb = release("4k DV | HDR", "Film.2024.Extended.Cut.2160p.WEB-DL.DV.HDR.H265\n💾 11 GB")

        val order = ranked(extended, theatrical, extendedWeb, device = tv, speedMbps = 25)

        assertEquals(listOf(extendedWeb, theatrical, extended), order)
    }

    @Test
    fun `a fitting release in the viewer's language comes before one without it`() {
        val remuxEnglish = release("4k DV | HDR", "Film.2024.2160p.UHD.BluRay.REMUX.DV.HDR\n💾 70 GB\n🇬🇧")
        val italian = release("4k DV | HDR", "Film.2024.2160p.WEB-DL.DV.HDR.ITA\n💾 12 GB\n🇮🇹")
        val english = release("4k DV | HDR", "Film.2024.2160p.WEB-DL.DV.HDR\n💾 11 GB\n🇬🇧")

        val order = ranked(remuxEnglish, italian, english, device = tv, speedMbps = 25)

        assertEquals(listOf(english, italian, remuxEnglish), order)
    }

    @Test
    fun `among fitting releases kept alike the higher bitrate wins`() {
        val big = release("4k DV | HDR", "Film.2024.2160p.UHD.BluRay.REMUX.DV.HDR\n💾 70 GB")
        val starved = release("4k DV | HDR", "Film.2024.2160p.WEB-DL.DV.HDR\n💾 6 GB")
        val rich = release("4k DV | HDR", "Film.2024.2160p.WEB-DL.DV.HDR.H265\n💾 12 GB")

        assertEquals(listOf(rich, starved, big), ranked(big, starved, rich, device = tv, speedMbps = 25))
    }

    @Test
    fun `the preferred quality counts releases taller than the screen at the screen's height`() {
        val big = release("4k DV | HDR", "Film.2024.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos\n💾 60 GB")
        val starved4k = release("4k DV | HDR", "Film.2024.2160p.WEB-DL.DV.HDR.H265\n💾 9 GB")
        val rich1080 = release("1080p DV | HDR", "Film.2024.1080p.BluRay.DV.HDR.x265\n💾 14 GB")
        val hd = release("720p DV | HDR", "Film.2024.720p.WEB-DL.DV.HDR.H265\n💾 3 GB")
        val listed = arrayOf(big, starved4k, rich1080, hd)

        assertEquals(
            listOf(rich1080, starved4k, hd, big),
            ranked(*listed, device = phone, speedMbps = 25, quality = PreferredQuality.Uhd),
        )
        assertEquals(
            listOf(starved4k, rich1080, hd, big),
            ranked(*listed, device = tv, speedMbps = 25, quality = PreferredQuality.Uhd),
        )
    }
}
