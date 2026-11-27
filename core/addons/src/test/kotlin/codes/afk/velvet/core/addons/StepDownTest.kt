package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Stepping down from the release playing when the connection can't keep up with it: the best lighter release of the
 * same video for the speed measured now, kept as S1 keeps the first release. The names are Torrentio's for Obsession
 * (tt37287335, 109 min), as RealDebrid has them ready.
 */
class StepDownTest {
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

    // 55.46 GB over 109 minutes: 68 Mb/s.
    private val remux =
        release(
            "4k DV | HDR",
            "Obsession.2025.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi.TrueH…\n" +
                "Obsession.2026.2160p.UHD.BluRay.Remux.DV.P7.HDR.MULTi[Ben The Men].mkv\n" +
                "👤 295 💾 55.46 GB ⚙️ TorrentGalaxy\nMulti Audio / 🇬🇧",
        )
    // 14.1 Mb/s.
    private val webDolbyVision =
        release("4k DV", "Obsession.2025.DV.2160p.WEB.h265-TRB\n👤 12 💾 11.53 GB ⚙️ TorrentGalaxy")
    // 26.6 Mb/s: lighter than the remux, but over the speed.
    private val webDolbyVisionHdr10Plus =
        release(
            "4k DV | HDR10+",
            "Obsession.2026.2160p.WEB-DL.UNRATED.DV.HDR10+.MULTi.FRE.LAT.Atmos.H265.MP4-BTM\n" +
                "👤 519 💾 21.74 GB ⚙️ ThePirateBay\nMulti Audio / 🇬🇧 / 🇪🇸 / 🇲🇽 / 🇫🇷",
        )
    // 11.7 Mb/s.
    private val webStandard = release("4k", "Obsession.2025.2160p.WEB.h265-TRB\n👤 1 💾 9.6 GB ⚙️ TorrentGalaxy")
    // 14.0 Mb/s.
    private val bdRipDolbyVision =
        release(
            "1080p DV | HDR",
            "Обсессия / Obsession (2025) UHD BDRip-HEVC 1080p | HDR | Dolby Vision P8 | D P | HDRezka Studio\n" +
                "👤 17 💾 11.42 GB ⚙️ Rutor\n🇬🇧 / 🇷🇺",
        )
    // 6.5 Mb/s.
    private val bdRipHdr10 =
        release(
            "1080p HDR",
            "Obsession (2025) (UHD BDRip 1080p AV1 HDR10 EAC3 Atmos) [OEP][CF278595].mkv\n" +
                "👤 68 💾 5.28 GB ⚙️ ThePirateBay\n🇬🇧 / 🇮🇹 / 🇪🇸 / 🇫🇷 / 🇩🇪 / 🇳🇱 / 🇸🇦",
        )
    // 10.8 Mb/s.
    private val bluRayStandard =
        release(
            "1080p",
            "Obsession 2026 1080p DUAL BluRay x264 EAC3 5 1 Atmos - HdT\n👤 266 💾 8.85 GB ⚙️ ThePirateBay\n" +
                "Dual Audio / 🇬🇧 / 🇹🇷",
        )
    // 2.5 Mb/s.
    private val ytsBluRay = release("1080p", "Obsession 2025 1080p BluRay\n👤 491 💾 2 GB ⚙️ YTS")
    // 6.0 Mb/s, but 4K.
    private val ytsWeb4k = release("4k", "Obsession 2025 2160p WEBRip\n👤 443 💾 4.87 GB ⚙️ YTS\n🇬🇧 / 🇪🇸")
    // 18.9 Mb/s, in Spanish only.
    private val spanish4k = release("4k", "Obsession (2025) [4k 2160p][Esp]\n👤 152 💾 15.46 GB ⚙️ Wolfmax4k\n🇪🇸")
    // 15.8 Mb/s, in Spanish only.
    private val spanish1080 =
        release("1080p", "Obsession (2025) [Bluray 1080p][Esp]\n👤 2 💾 12.89 GB ⚙️ Wolfmax4k\n🇪🇸")
    // 1.22 Mb/s.
    private val ytsHd = release("720p", "Obsession 2025 720p BluRay\n👤 266 💾 998.63 MB ⚙️ YTS")
    // 0.44 Mb/s.
    private val englishSd = release("480p", "Obsession 2026 WEB-DL English 480p 350MB\n👤 1 💾 363.16 MB ⚙️ EXT")

    /** The POCO F4: a 1080 × 2400 panel that shows Dolby Vision, and decoders that play up to 4K. */
    private val phone = FakeDevice(screenLines = Resolution.FullHd.height)

    /** A 4K TV that shows Dolby Vision. */
    private val tv = FakeDevice(screenLines = Resolution.Uhd.height)

    private fun lighter(
        playing: Stream,
        vararg offered: Stream,
        device: PlaybackCapabilities,
        speedMbps: Double = 25.0,
        heard: List<String> = listOf("eng", "en"),
        measuredBps: Long? = null,
    ): Stream? {
        val release = releaseOf(torrentio, 0, playing, null, obsession)
        val viewing = Viewing(PreferredQuality.Best, heard, (speedMbps * 1_000_000).toLong(), obsession)
        val need = measuredBps ?: checkNotNull(release.bitrateBps)
        return lighterRelease(
                PlayingRelease(release, need),
                listOf(AddonResponse(torrentio, Outcome.Success(listOf(playing) + offered))),
                emptyList(),
                viewing,
                device,
            )
            ?.stream
    }

    @Test
    fun `on a 4K TV at 25 Mb·s the remux steps down to the fitting 2160p WEB with Dolby Vision`() {
        val offered = arrayOf(webDolbyVisionHdr10Plus, bdRipDolbyVision, webStandard, webDolbyVision, bdRipHdr10)

        assertEquals(webDolbyVision, lighter(remux, *offered, device = tv))
    }

    @Test
    fun `on a 1080p phone at 25 Mb·s the remux steps down to a fitting 1080p with Dolby Vision`() {
        val offered = arrayOf(webDolbyVisionHdr10Plus, bluRayStandard, bdRipHdr10, bdRipDolbyVision, ytsBluRay)

        assertEquals(bdRipDolbyVision, lighter(remux, *offered, device = phone))
    }

    @Test
    fun `on a phone without Dolby Vision the remux steps down to a fitting 1080p in HDR`() {
        val hdr10Phone = FakeDevice(screen = setOf(DynamicRange.Hdr10), screenLines = Resolution.FullHd.height)
        val offered = arrayOf(bluRayStandard, bdRipHdr10, ytsBluRay)

        assertEquals(bdRipHdr10, lighter(remux, *offered, device = hdr10Phone))
    }

    @Test
    fun `on a 1080p phone the 1080p beats a 2160p that shows the same there, on a 4K TV the 2160p wins`() {
        // The 2160p WEB (14.1 Mb/s) and the 1080p BDRip (14.0) both keep Dolby Vision at 1080 lines on the phone: the
        // one no taller than its screen shows the same picture for less decoding. The TV shows the WEB's 2160.
        val offered = arrayOf(webDolbyVisionHdr10Plus, bdRipDolbyVision, webStandard, webDolbyVision, bluRayStandard)

        assertEquals(bdRipDolbyVision, lighter(remux, *offered, device = phone))
        assertEquals(webDolbyVision, lighter(remux, *offered, device = tv))
    }

    @Test
    fun `the audio language heard is kept, even over a release that keeps the height`() {
        // At 30 Mb/s the Spanish 4K (18.9 Mb/s) fits and keeps 2160 lines; the English 1080p is what is heard.
        val offered = arrayOf(spanish4k, bluRayStandard)

        assertEquals(bluRayStandard, lighter(remux, *offered, device = tv, speedMbps = 30.0))
    }

    @Test
    fun `with only releases in another language lighter, nothing is chosen`() {
        assertNull(lighter(remux, spanish4k, spanish1080, device = tv, speedMbps = 30.0))
    }

    @Test
    fun `with no language known for what is heard, any language will do`() {
        assertEquals(spanish4k, lighter(remux, spanish4k, device = tv, speedMbps = 30.0, heard = emptyList()))
    }

    @Test
    fun `it never steps up, so a lighter 4K is not taken in place of a 1080p`() {
        // From the 1080p BluRay (10.8 Mb/s) at 8 Mb/s: the 4K WEBRip is lighter (6.0) but taller.
        assertEquals(ytsBluRay, lighter(bluRayStandard, ytsWeb4k, ytsBluRay, device = tv, speedMbps = 8.0))
    }

    // 22.07 GB: 27.0 Mb/s.
    private val bluRayEnglishLatino =
        release(
            "4k DV | HDR",
            "Obsession.2025.2026.2160p.UHD.BluRay.DV.HDR.ENG.LATINO.DDP5.1.H265.MP4-BTM\n" +
                "👤 131 💾 22.07 GB ⚙️ ThePirateBay\n🇬🇧 / 🇪🇸 / 🇲🇽",
        )
    // 20.03 GB: 24.5 Mb/s, 9 % lighter than the BTM BluRay.
    private val bluRayQxR =
        release(
            "4k DV | HDR",
            "Obsession (2026) (2160p UHD BluRay x265 10bit DV HDR TrueHD Atmos 7.1 English French Spanish r00t) " +
                "[QxR]\n👤 240 💾 20.03 GB ⚙️ 1337x\n🇬🇧 / 🇪🇸 / 🇫🇷",
        )
    // 16.34 GB: 20.0 Mb/s, 18 % lighter than the QxR BluRay.
    private val czechEnglish =
        release(
            "4k DV | HDR",
            "Posedlost / Obsession (2026)(CZ/EN)[2160p][HDR10/DV][HEVC]\n👤 33 💾 16.34 GB ⚙️ EXT\n🇬🇧 / 🇨🇿",
        )

    @Test
    fun `a release only 9 percent lighter is not worth a switch, so nothing happens`() {
        // At 12 Mb/s neither keeps up: the QxR BluRay would cost a re-buffer and stall the same.
        assertNull(lighter(bluRayEnglishLatino, bluRayQxR, device = tv, speedMbps = 12.0))
    }

    @Test
    fun `a release a step of 15 percent lighter or more is taken`() {
        assertEquals(czechEnglish, lighter(bluRayQxR, czechEnglish, device = tv, speedMbps = 12.0))
    }

    @Test
    fun `nothing lighter means nothing`() {
        assertNull(lighter(webDolbyVision, remux, webDolbyVisionHdr10Plus, device = tv, speedMbps = 5.0))
    }

    @Test
    fun `with none lighter that fits, the nearest lighter one is taken`() {
        // At 12 Mb/s a release fits up to 9, and none is under 12 either: the WEB needs 14.1 and the BDRip 14.0 (one
        // step of 15 % over, both keeping Dolby Vision, so the smaller overshoot), the HDR10+ WEB-DL 26.6.
        val offered = arrayOf(webDolbyVisionHdr10Plus, webDolbyVision, bdRipDolbyVision)

        assertEquals(bdRipDolbyVision, lighter(remux, *offered, device = tv, speedMbps = 12.0))
    }

    @Test
    fun `a release that must be downloaded first is never stepped down to`() {
        val downloading = release("4k DV", "Obsession.2025.DV.2160p.WEB.h265-TRB\n💾 11.53 GB", ready = false)

        assertEquals(bdRipDolbyVision, lighter(remux, downloading, bdRipDolbyVision, device = tv))
    }

    @Test
    fun `a release whose readiness nothing says, from an add-on that plays through a debrid service, is never taken`() {
        // The add-on's other releases say RealDebrid has them; this one says nothing, so it may need a download.
        val unsaid = webDolbyVision.copy(name = "Torrentio\n4k DV")

        assertEquals(bdRipDolbyVision, lighter(remux, unsaid, bdRipDolbyVision, device = tv))
    }

    @Test
    fun `a measured bitrate stands in for a release whose bitrate is unknown`() {
        // The playing release says no size: what the player measured (20 Mb/s) is what lighter is measured against.
        val unsized = release("4k DV | HDR", "Obsession.2025.2160p.UHD.BluRay.DV.HDR.x265")

        assertEquals(webDolbyVision, lighter(unsized, webDolbyVision, device = tv, measuredBps = 20_000_000))
    }

    @Test
    fun `below 720p a step down is chosen, and asks first`() {
        // From the 720p BluRay (1.22 Mb/s) at 0.8 Mb/s, only the 480p (0.44) fits.
        val chosen = lighter(ytsHd, englishSd, device = tv, speedMbps = 0.8)

        assertEquals(englishSd, chosen)
        assertTrue(releaseOf(torrentio, 0, englishSd, null, obsession).isBelowHd)
        assertFalse(releaseOf(torrentio, 0, ytsHd, null, obsession).isBelowHd)
    }

    @Test
    fun `a 720p that fits is kept before a 480p that fits better`() {
        // From the 1080p YTS (2.5 Mb/s) at 2 Mb/s: both fit (up to 1.5); the 720p keeps more of the picture.
        assertEquals(ytsHd, lighter(ytsBluRay, englishSd, ytsHd, device = tv, speedMbps = 2.0))
    }
}
