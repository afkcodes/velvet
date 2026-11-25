package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import codes.afk.velvet.core.playback.DolbyVisionFormats.of
import codes.afk.velvet.core.playback.DolbyVisionFormats.phoneDecoders
import codes.afk.velvet.core.playback.DolbyVisionFormats.profile7
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Which tracks are converted from profile 7 to 8.1 on a device, and when libdovi is loaded for them. */
@OptIn(UnstableApi::class)
class Profile7ConversionTest {
    private val converter = FakeRpuConverter()
    private val logger = RecordingLogger()
    private var loads = 0

    private fun conversion(
        decoders: List<DolbyVisionDecoder> = phoneDecoders,
        screenShowsDolbyVision: Boolean = true,
        loads: RpuConverter? = converter,
    ) =
        Profile7Conversion(
            decoders = { decoders },
            screenShowsDolbyVision = { screenShowsDolbyVision },
            loadConverter = {
                this.loads++
                loads
            },
            logger = logger,
        )

    @Test
    fun `profile 7 is converted where a decoder takes profile 8 and the screen shows Dolby Vision`() {
        assertSame(converter, conversion().converterFor(profile7))
    }

    @Test
    fun `without a decoder that takes profile 8 at the stream's level, libdovi isn't even loaded`() {
        val profile5Only = listOf(DolbyVisionDecoder("c2.dolby.decoder.hevc", listOf(DolbyVisionSupport(5, 9))))
        val lowLevel = listOf(DolbyVisionDecoder("c2.dolby.decoder.hevc", listOf(DolbyVisionSupport(8, 5))))

        assertNull(conversion(decoders = profile5Only).converterFor(profile7))
        assertNull(conversion(decoders = lowLevel).converterFor(profile7))
        assertNull(conversion(decoders = emptyList()).converterFor(profile7))
        assertEquals(0, loads)
    }

    @Test
    fun `on a screen without Dolby Vision profile 7 plays its base layer, as Media3 would play profile 8 there`() {
        assertNull(conversion(screenShowsDolbyVision = false).converterFor(profile7))
        assertEquals(0, loads)
        assertEquals(
            "DolbyVision: profile 7 is not converted (Dolby Vision decoders here take profiles [4, 5, 8, 9]; the " +
                "screen shows Dolby Vision: false); profile 7 plays its HDR10 base layer",
            logger.lines.single(),
        )
    }

    @Test
    fun `where libdovi doesn't load, profile 7 plays its base layer and the log says why`() {
        val conversion = conversion(loads = null)

        assertNull(conversion.converterFor(profile7))
        assertNull(conversion.converterFor(profile7))
        assertEquals(1, loads)
        assertEquals(1, logger.lines.count { it.contains("libdovi is not available here") })
    }

    @Test
    fun `other streams are never converted and never load libdovi`() {
        val hevc = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).build()

        for (format in listOf(hevc, of("dvhe.08.06"), of("dvhe.05.06"), of("dvav.09.05"))) {
            assertNull(format.codecs, conversion().converterFor(format))
        }
        assertEquals(0, loads)
    }

    @Test
    fun `a device whose decoder takes profile 7 plays it as it is`() {
        val takesProfile7 = listOf(DolbyVisionDecoder("dv", listOf(DolbyVisionSupport(7, 9), DolbyVisionSupport(8, 9))))

        assertNull(conversion(decoders = takesProfile7).converterFor(profile7))
    }

    @Test
    fun `libdovi is loaded once for every track`() {
        val conversion = conversion()

        repeat(3) { conversion.converterFor(profile7) }

        assertEquals(1, loads)
    }

    @Test
    fun `after giving up nothing more is converted, and that is logged once`() {
        val conversion = conversion()

        conversion.giveUp("libdovi failed on 24 RPUs in a row")
        conversion.giveUp("a sample it can't read")

        assertNull(conversion.converterFor(profile7))
        val warning = "libdovi failed on 24 RPUs in a row; profile 7 plays its HDR10 base layer from the next key frame"
        assertEquals("DolbyVision: $warning", logger.lines.first())
        assertEquals(1, logger.lines.count { it.endsWith("from the next key frame") })
    }

    @Test
    fun `a converted format says profile 8 in its codec string and keeps everything else`() {
        val source = of("dvh1.07.06").buildUpon().setMetadata(Metadata(FakeEntry)).build()

        val converted = Profile7Conversion.asProfile81(source, "libdovi 3.4.0")

        assertEquals("dvh1.08.06", converted.codecs)
        assertEquals(
            source.buildUpon().setCodecs("dvh1.08.06").setMetadata(null).build(),
            converted.buildUpon().setMetadata(null).build(),
        )
        assertEquals(FakeEntry, converted.metadata!![0])
        assertEquals(ConvertedToProfile81(7, "libdovi 3.4.0"), converted.conversionToProfile81())
        assertNull(source.conversionToProfile81())
    }

    @Test
    fun `the library is not on the machine running the tests, so it never converts here`() {
        assertNull(LibDoviConverter.load())
    }

    private object FakeEntry : Metadata.Entry
}
