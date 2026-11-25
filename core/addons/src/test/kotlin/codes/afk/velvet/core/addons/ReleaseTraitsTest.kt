package codes.afk.velvet.core.addons

import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DolbyVisionTrait
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.ReleaseTraits
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamHints
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What playing a release takes, read from its name: the Dolby Vision profile is the one thing guessed. */
class ReleaseTraitsTest {
    private val hints = StreamHints(null, null, null, null, emptyMap(), emptyMap(), emptyList())

    private fun traits(text: String, detail: SearchResult? = null): ReleaseTraits =
        traitsOf(
            Stream(
                StreamSource.Url("https://cdn.example.net/fake-token/video.mkv"),
                null,
                null,
                emptyList(),
                hints.copy(filename = text),
            ),
            detail,
        )

    private fun profileOf(text: String): DolbyVisionTrait? = traits(text).dolbyVision

    private fun assertGuessed(profile: DolbyVisionProfile, vararg names: String) = names.forEach {
        assertEquals(it, DolbyVisionTrait(profile, stated = false), profileOf(it))
    }

    private fun assertStated(profile: DolbyVisionProfile, vararg names: String) = names.forEach {
        assertEquals(it, DolbyVisionTrait(profile, stated = true), profileOf(it))
    }

    @Test
    fun `DV on a disc remux is profile 7`() {
        assertGuessed(
            DolbyVisionProfile.Profile7,
            "Dune.Part.Two.2024.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC.TrueHD.Atmos.7.1-FraMeSToR",
            "Oppenheimer.2023.2160p.UHD.Blu-ray.REMUX.DV.HDR10.HEVC.TrueHD.7.1-FGT",
            "Blade.Runner.2049.2017.UHD.BDRemux.2160p.DV.HDR10.TrueHD.Atmos",
            "Dune 2021 2160p UHD BD DV HDR10 DTS-HD MA 5.1",
            "Dune.2021.UHD.BluRay.2160p.DDP.7.1.DV.HEVC-HDT",
        )
    }

    @Test
    fun `DV on a web release with no HDR10 named is profile 5`() {
        assertGuessed(
            DolbyVisionProfile.Profile5,
            "Foundation.S02E01.2160p.WEB-DL.DDP5.1.Atmos.DV.H.265-FLUX",
            "Ripley.S01E01.2160p.WEBRip.x265.10bit.DV-GRP",
            "The.Mandalorian.S03E01.2160p.WEB.DV.DDP5.1.H265",
        )
    }

    @Test
    fun `DV with HDR10 named on a web release is an 8_1 hybrid, profile 8`() {
        assertGuessed(
            DolbyVisionProfile.Profile8,
            "The.Batman.2022.2160p.WEB-DL.DDP5.1.Atmos.DV.HDR10.H.265-FLUX",
            "Dune.Part.Two.2024.2160p.MAX.WEB-DL.DDP5.1.Atmos.DV.HDR.H.265-FLUX",
            "Avatar.The.Way.of.Water.2022.2160p.WEB-DL.HDR10+DV.DDP5.1.Atmos",
            "Barbie.2023.2160p.AMZN.WEB-DL.Dolby.Vision.HDR10.DDP5.1",
        )
    }

    @Test
    fun `a re-encode of a disc is profile 8 not profile 7`() {
        assertGuessed(
            DolbyVisionProfile.Profile8,
            "Blade.Runner.2049.2017.2160p.UHD.BluRay.x265.10bit.HDR.DV.TrueHD.7.1-GRP",
        )
    }

    @Test
    fun `DV with no source named is profile 8, the most common`() {
        assertGuessed(DolbyVisionProfile.Profile8, "Torrentio 4k DV | HDR", "Movie.2160p.DV.mkv")
    }

    @Test
    fun `a profile the name states wins over the guess, and is marked as stated`() {
        assertStated(
            DolbyVisionProfile.Profile7,
            "Movie.2160p.WEB-DL.DV.P7.H265",
            "Movie.2160p.UHD.BluRay.REMUX.DV.FEL.HEVC",
            "Movie.2160p.UHD.BluRay.REMUX.DV.MEL.HEVC",
            "Movie.2160p.DoVi.Profile.7.HEVC",
            "Movie.2160p.DV7.HDR10",
        )
        assertStated(
            DolbyVisionProfile.Profile8,
            "Movie.2160p.UHD.BluRay.REMUX.DV.P8.HEVC",
            "Movie.2160p.WEB-DL.DV.P8.1.HDR10",
            "Movie.2160p.WEB-DL.DoVi.Profile.8.H265",
        )
        assertStated(
            DolbyVisionProfile.Profile5,
            "Movie.2160p.WEB-DL.DV.HDR10.P5.H265",
            "Movie.2160p.WEB-DL.DV.Profile5",
            "Movie.2160p.WEB-DL.Dolby.Vision.DV5",
        )
    }

    @Test
    fun `a channel layout or a codec is not a profile`() {
        assertGuessed(DolbyVisionProfile.Profile5, "Movie.2160p.WEB-DL.DV.DDP5.1.H.265", "Movie.2160p.WEB-DL.DV.5.1")
        assertGuessed(DolbyVisionProfile.Profile7, "Movie.2160p.UHD.BluRay.REMUX.DV.DDP7.1.HEVC")
    }

    @Test
    fun `a release that is not Dolby Vision has no profile`() {
        assertNull(profileOf("Movie.2160p.WEB-DL.HDR10.DDP5.1.H265"))
        assertNull(profileOf("Movie.1080p.BluRay.x264.P8"))
        assertNull(profileOf("Movie.2160p.WEB-DL.HDRip.x265"))
    }

    @Test
    fun `the profile is only there when the dynamic range is Dolby Vision`() {
        val dv = traits("Movie.2160p.UHD.BluRay.REMUX.DV.HDR.HEVC")
        assertEquals(DynamicRange.DolbyVision, dv.dynamicRange)
        assertEquals(DolbyVisionProfile.Profile7, dv.dolbyVision?.profile)

        val hdr = traits("Movie.2160p.WEB-DL.HDR10+.H265")
        assertEquals(DynamicRange.Hdr10Plus, hdr.dynamicRange)
        assertNull(hdr.dolbyVision)
    }

    @Test
    fun `the codec is the one the name says, from an encoder or a codec name`() {
        val expected =
            mapOf(
                "Movie.2160p.WEB-DL.DDP5.1.H.265-FLUX" to VideoCodec.Hevc,
                "Movie.1080p.BluRay.x265.10bit-GRP" to VideoCodec.Hevc,
                "Movie.2160p.UHD.BluRay.REMUX.HEVC.TrueHD" to VideoCodec.Hevc,
                "Movie.1080p.WEB-DL.DDP5.1.H264-GRP" to VideoCodec.Avc,
                "Movie.1080p.BluRay.x264-SPARKS" to VideoCodec.Avc,
                "Movie.1080p.BluRay.REMUX.AVC.DTS-HD.MA.5.1" to VideoCodec.Avc,
                "Movie.2160p.WEB-DL.AV1.Opus" to VideoCodec.Av1,
            )
        expected.forEach { (name, codec) -> assertEquals(name, codec, traits(name).videoCodec) }
        assertNull(traits("Movie.1080p.WEB-DL.DDP5.1").videoCodec)
    }

    @Test
    fun `the resolution is the one the release says`() {
        assertEquals(Resolution.Uhd, traits("Movie.2160p.WEB-DL.H265").resolution)
        assertEquals(Resolution.FullHd, traits("Movie.1080p.WEB-DL.H264").resolution)
        assertNull(traits("Movie.WEB-DL").resolution)
    }

    @Test
    fun `4320p and a whole-word 8K are 8K, and the upscale names no codec`() {
        val upscale = traits("Obsession (2025) 4320p HDR Ai Upscale -Mesc.mkv")

        assertEquals(Resolution.EightK, upscale.resolution)
        assertNull(upscale.videoCodec)
        assertEquals(Resolution.EightK, traits("Movie.2024.8K.HDR.HEVC-GRP").resolution)
        assertNull(traits("Movie.2024.FLAC.8Khz.mkv").resolution)
    }

    @Test
    fun `the Search API's tags count as much as the name`() {
        val detail =
            SearchResult(
                source = null,
                filename = null,
                bingeGroup = null,
                resolution = "2160p",
                quality = "WEB-DL",
                encode = "HEVC",
                visualTags = listOf("HDR10", "DV"),
                audioTags = listOf("Atmos"),
                releaseGroup = null,
                sizeBytes = null,
                bitrate = null,
                seeders = null,
                service = null,
                cached = null,
                indexer = null,
            )

        val result = traits("Movie", detail)

        assertEquals(Resolution.Uhd, result.resolution)
        assertEquals(VideoCodec.Hevc, result.videoCodec)
        assertEquals(DynamicRange.DolbyVision, result.dynamicRange)
        assertEquals(DolbyVisionTrait(DolbyVisionProfile.Profile8, stated = false), result.dolbyVision)
    }
}
