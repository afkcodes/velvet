package codes.afk.velvet.core.addons

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.AudioFormat
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** How a release's own text is read: the naming conventions of release names and of the add-ons that show them. */
class ReleaseQualityTest {
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun release(name: String?, description: String? = null, filename: String? = null) =
        Stream(
            StreamSource.Url("https://cdn.example.net/fake-token/video.mkv"),
            name,
            description,
            emptyList(),
            hints.copy(filename = filename),
        )

    /** What one release whose name is [text] offers. */
    private fun of(text: String): QualitySummary =
        checkNotNull(
            summarizeQuality(
                listOf(AddonResponse(addon("torrentio"), Outcome.Success(listOf(release(text))))),
                emptyList(),
                false,
                PlaysEverything,
            )
        )

    private fun <T> assertEach(expected: T?, texts: List<String>, part: (QualitySummary) -> T?) = texts.forEach {
        assertEquals(it, expected, part(of(it)))
    }

    @Test
    fun `2160p, 4K and UHD are 4K, and 1080p is 1080p`() {
        assertEach(
            Resolution.Uhd,
            listOf(
                "Dune.Part.Two.2024.2160p.WEB-DL.DV.HDR.mkv",
                "Torrentio\n4k DV | HDR",
                "[TB+] AIOStreams 4K",
                "Dune Part Two 2024 UHD BluRay REMUX",
                "dune.part.two.2024.2160P.mkv",
            ),
        ) {
            it.resolution
        }
        assertEach(Resolution.FullHd, listOf("Dune.Part.Two.2024.1080p.BluRay.x264", "Torrentio\n1080p")) {
            it.resolution
        }
    }

    @Test
    fun `a height in pixels wins over the 4K or UHD of its source`() {
        assertEach(Resolution.FullHd, listOf("Dune.2021.1080p.UHD.BluRay.x265.HDR", "Movie.4K.Remaster.1080p.BluRay")) {
            it.resolution
        }
    }

    @Test
    fun `4320p and 8K are 8K`() {
        assertEach(
            Resolution.EightK,
            listOf(
                "Obsession (2025) 4320p HDR Ai Upscale 7.1 Atmos + 5.1 Multidub/Sub MKV -Mesc",
                "Torrentio\n4320p HDR",
                "Movie.2024.8K.HDR.HEVC-GRP",
                "Movie 2024 8K UHD HEVC",
            ),
        ) {
            it.resolution
        }
    }

    @Test
    fun `a height in pixels wins over the 8K of its master`() {
        assertEquals(Resolution.Uhd, of("Movie.1962.2160p.8K.Remaster.BluRay.x265").resolution)
    }

    @Test
    fun `lower resolutions are known as what they are`() {
        assertEquals(Resolution.Hd, of("Movie.2019.720p.WEB-DL.x264").resolution)
        assertEquals(Resolution.Sd, of("Movie.2019.480p.DVDRip").resolution)
    }

    @Test
    fun `a resolution tag inside another word is not one`() {
        assertEach(
            null,
            listOf(
                "The.4Kids.Hour.mkv",
                "Halo.2160.mkv",
                "Movie.21080p.mkv",
                "Some stream",
                "Movie.FLAC.8Khz.mkv",
                "Movie.14320p.mkv",
                "Movie.48K.mkv",
            ),
        ) {
            it.resolution
        }
    }

    @Test
    fun `the file name counts as much as the name`() {
        assertEquals(Resolution.Uhd, resolutionOf(release("Torrentio", filename = "Dune.2024.2160p.mkv"), null))
        assertEquals(Resolution.FullHd, resolutionOf(release("Torrentio", "Dune.2024.1080p.WEB-DL"), null))
    }

    @Test
    fun `the file name's height wins over the name's, and a file name with none leaves it to the name`() {
        assertEquals(
            Resolution.FullHd,
            resolutionOf(release("Torrentio\n2160p", filename = "Movie.2024.1080p.WEB-DL.mkv"), null),
        )
        assertEquals(
            Resolution.Uhd,
            resolutionOf(release("Torrentio\n2160p", filename = "Movie.2024.WEB-DL.mkv"), null),
        )
        assertEquals(Resolution.Uhd, resolutionOf(release("Torrentio\n4k", "Movie.2024.WEB-DL", "Movie.mkv"), null))
    }

    @Test
    fun `DV, DoVi and Dolby Vision are Dolby Vision`() {
        assertEach(
            DynamicRange.DolbyVision,
            listOf(
                "Dune.Part.Two.2024.2160p.WEB-DL.DV.HDR.H.265-FLUX",
                "Movie.2160p.DoVi.HEVC",
                "Movie 2160p Dolby Vision TrueHD",
                "Movie.2160p.Dolby.Vision.mkv",
                "Movie.2160p.DolbyVision.mkv",
                "Torrentio\n4k DV | HDR",
            ),
        ) {
            it.dynamicRange
        }
    }

    @Test
    fun `HDR10+ and HDR10Plus are HDR10+`() {
        assertEach(
            DynamicRange.Hdr10Plus,
            listOf("Movie.2160p.AMZN.WEB-DL.DDP5.1.HDR10+.H.265", "Movie.HDR10Plus.mkv"),
        ) {
            it.dynamicRange
        }
    }

    @Test
    fun `HDR10 and a bare HDR are HDR10`() {
        assertEach(
            DynamicRange.Hdr10,
            listOf("Movie.2160p.BluRay.HDR10.x265", "Movie.2160p.WEB-DL.HDR.H.265", "4k | hdr"),
        ) {
            it.dynamicRange
        }
    }

    @Test
    fun `the best format a release names counts`() {
        assertEquals(DynamicRange.DolbyVision, of("Movie.2160p.HDR10+.DV.HEVC").dynamicRange)
        assertEquals(DynamicRange.Hdr10Plus, of("Movie.2160p.HDR10.HDR10+.HEVC").dynamicRange)
    }

    @Test
    fun `sources and standard dynamic range are not HDR`() {
        assertEach(
            null,
            listOf("Movie.1080p.HDRip.x264", "Movie.DVDRip.XviD", "Movie.2160p.SDR.mkv", "Movie.HLG.mkv", "Movie.HDTV"),
        ) {
            it.dynamicRange
        }
    }

    @Test
    fun `Atmos is Atmos, whatever carries it`() {
        assertEach(
            AudioFormat.Atmos,
            listOf(
                "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR.TrueHD.Atmos.7.1-GRP",
                "Dune.Part.Two.2024.1080p.WEB-DL.DDP5.1.Atmos.H.264-GRP",
                "💾 78.4 GB 📺 DV | HDR10 🔊 TrueHD Atmos",
                "movie 1080p ddp atmos",
            ),
        ) {
            it.audio
        }
    }

    @Test
    fun `7_1 in all its spellings`() {
        assertEach(
            AudioFormat.Surround71,
            listOf(
                "Movie.2160p.BluRay.TrueHD.7.1-GRP",
                "Movie 2160p DD+ 7.1",
                "Movie TrueHD 7.1",
                "Movie.DTS-HD.MA.7.1.x264",
                "Movie.LPCM7.1.mkv",
                "Movie.TrueHD.7.1.4.mkv",
                "Movie.1080p.AAC.8CH",
                "Movie 1080p 8ch",
                "Movie 1080p TrueHD 7 1",
            ),
        ) {
            it.audio
        }
    }

    @Test
    fun `5_1 in all its spellings`() {
        assertEach(
            AudioFormat.Surround51,
            listOf(
                "Movie.1080p.WEB-DL.DDP5.1.H.264-GRP",
                "Movie.1080p.WEB-DL.DD5.1.H.264",
                "Movie DTS-HD MA 5.1",
                "Movie.AAC5.1.mkv",
                "Movie 1080p Dolby Digital Plus 5.1",
                "Movie.1080p.6CH.x265",
                "Movie 2023 1080p WEB-DL DDP5 1 H 264-FLUX",
                "Movie_1080p_AC3_5.1_x264",
            ),
        ) {
            it.audio
        }
    }

    @Test
    fun `the best layout a release names counts`() {
        assertEquals(AudioFormat.Surround71, of("Movie.TrueHD.7.1.AC3.5.1.mkv").audio)
    }

    @Test
    fun `sizes, bitrates, episodes and stereo are not surround`() {
        assertEach(
            null,
            listOf(
                "Movie.2160p.WEB-DL.H.265\n💾 5.1 GB ⚙️ 1337x",
                "Movie\n📦 7.1GB",
                "Movie\n📊 5.1 Mbps",
                "Show.S02E05.1080p.WEB.x264",
                "Movie.AAC2.0.H.264",
                "Movie Part 5 1080p",
                "Movie.x265.10bit",
            ),
        ) {
            it.audio
        }
    }

    @Test
    fun `underscores separate words like dots`() {
        val summary = of("Movie_2160p_DV_HDR10_TrueHD_7.1")
        assertEquals(Resolution.Uhd, summary.resolution)
        assertEquals(DynamicRange.DolbyVision, summary.dynamicRange)
        assertEquals(AudioFormat.Surround71, summary.audio)
    }

    @Test
    fun `a release that names nothing has nothing`() {
        val summary = of("[RD+] Some add-on\nMovie")
        assertNull(summary.resolution)
        assertNull(summary.dynamicRange)
        assertNull(summary.audio)
    }
}
