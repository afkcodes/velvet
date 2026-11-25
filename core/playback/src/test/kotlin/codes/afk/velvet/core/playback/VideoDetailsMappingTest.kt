package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ColorInfo
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class VideoDetailsMappingTest {
    /**
     * HDR static metadata as Media3 writes it: type 0, BT.2020's primaries and D65 in units of 0.00002, then the
     * mastering display's most and least light in whole nits, MaxCLL and MaxFALL.
     */
    private fun staticInfo(maxNits: Int, minNits: Int, maxCll: Int, maxFall: Int): ByteArray {
        val buffer = ByteBuffer.allocate(25).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put(0)
        listOf(35_400, 14_600, 8_500, 39_850, 6_550, 2_300, 15_635, 16_450).forEach { buffer.putShort(it.toShort()) }
        listOf(maxNits, minNits, maxCll, maxFall).forEach { buffer.putShort(it.toShort()) }
        return buffer.array()
    }

    private fun pq(hdrStaticInfo: ByteArray? = null) =
        ColorInfo.Builder()
            .setColorSpace(C.COLOR_SPACE_BT2020)
            .setColorTransfer(C.COLOR_TRANSFER_ST2084)
            .setColorRange(C.COLOR_RANGE_LIMITED)
            .setHdrStaticInfo(hdrStaticInfo)
            .setLumaBitdepth(10)
            .setChromaBitdepth(10)
            .build()

    @Test
    fun `the colour is named by its standards`() {
        assertEquals(VideoColour("BT.2020", "PQ", "Limited"), VideoDetailsMapping.colourOf(pq()))
        assertEquals(
            VideoColour("BT.709", "SDR", "Full"),
            VideoDetailsMapping.colourOf(
                ColorInfo.Builder()
                    .setColorSpace(C.COLOR_SPACE_BT709)
                    .setColorTransfer(C.COLOR_TRANSFER_SDR)
                    .setColorRange(C.COLOR_RANGE_FULL)
                    .build()
            ),
        )
        assertEquals(
            VideoColour(null, "HLG", null),
            VideoDetailsMapping.colourOf(ColorInfo.Builder().setColorTransfer(C.COLOR_TRANSFER_HLG).build()),
        )
        assertNull(VideoDetailsMapping.colourOf(ColorInfo.Builder().setLumaBitdepth(8).build()))
    }

    @Test
    fun `HDR static metadata decodes to the mastering light, MaxCLL and MaxFALL`() {
        assertEquals(
            HdrMastering(maxNits = 1000, minNits = 0, maxContentLight = 1_400, maxFrameAverageLight = 400),
            VideoDetailsMapping.mastering(staticInfo(1000, 0, 1_400, 400)),
        )
        assertEquals(4000, VideoDetailsMapping.mastering(staticInfo(4000, 0, 0, 0))?.maxNits)
    }

    @Test
    fun `a value of 0 is unknown, and metadata that isn't type 1 says nothing`() {
        assertEquals(
            HdrMastering(maxContentLight = 800, maxFrameAverageLight = 300),
            VideoDetailsMapping.mastering(staticInfo(0, 0, 800, 300)),
        )
        assertNull(VideoDetailsMapping.mastering(staticInfo(0, 0, 0, 0)))
        assertNull(VideoDetailsMapping.mastering(staticInfo(1000, 0, 0, 0).also { it[0] = 1 }))
        assertNull(VideoDetailsMapping.mastering(ByteArray(10)))
    }

    @Test
    fun `MaxCLL and MaxFALL of 1000 and 200 from a Matroska file are Media3's stand-in, so they are left out`() {
        val defaults = staticInfo(1000, 0, 1000, 200)

        assertEquals(HdrMastering(1000, 0), VideoDetailsMapping.mastering(defaults, matroskaDefaults = true))
        assertEquals(HdrMastering(1000, 0, 1000, 200), VideoDetailsMapping.mastering(defaults))
    }

    @Test
    fun `the details gather the codec string, bit depth, colour, metadata and pixel shape`() {
        val format =
            Format.Builder()
                .setSampleMimeType(MimeTypes.VIDEO_H265)
                .setCodecs("hvc1.2.4.L153.B0")
                .setColorInfo(pq(staticInfo(1000, 0, 1_400, 400)))
                .setContainerMimeType(MimeTypes.VIDEO_MATROSKA)
                .setPixelWidthHeightRatio(4f / 3f)
                .build()

        val details = VideoDetailsMapping.details(format, null)

        assertEquals("hvc1.2.4.L153.B0", details.codecString)
        assertEquals("Main 10", details.profile)
        assertEquals("5.1", details.level)
        assertEquals(10, details.bitDepth)
        assertEquals(1_400, details.mastering?.maxContentLight)
        assertEquals(4f / 3f, details.pixelAspectRatio)
    }

    @Test
    fun `square pixels and an unknown depth are left out, and a codec string's own depth stands in`() {
        val av1 = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_AV1).setCodecs("av01.0.13M.10").build()

        val details = VideoDetailsMapping.details(av1, null)

        assertNull(details.pixelAspectRatio)
        assertEquals(10, details.bitDepth)
        assertNull(VideoDetailsMapping.details(Format.Builder().build(), null).bitDepth)
    }
}
