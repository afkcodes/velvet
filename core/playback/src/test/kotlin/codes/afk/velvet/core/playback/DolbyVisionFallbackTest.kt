package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which stream the device plays as Dolby Vision and which as its HEVC base layer. */
@OptIn(UnstableApi::class)
class DolbyVisionFallbackTest {
    private fun stream(codecs: String): DolbyVisionStream =
        DolbyVisionStream.of(
            Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).setCodecs(codecs).build()
        )!!

    private fun decoder(vararg support: Pair<Int, Int>, name: String = "c2.dolby.decoder.hevc") =
        DolbyVisionDecoder(name, support.map { DolbyVisionSupport(it.first, it.second) })

    // The Snapdragon 870's Dolby Vision decoder: profiles 4, 5, 8 and 9 up to 4K at 60, not profile 7.
    private val phone = listOf(decoder(4 to 9, 5 to 9, 8 to 9, 9 to 9))

    @Test
    fun `profile 7 plays its base layer when no Dolby Vision decoder takes profile 7`() {
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.07.06"), phone))
    }

    @Test
    fun `profile 7 stays Dolby Vision where a decoder takes it`() {
        val player = listOf(decoder(7 to 9, 8 to 9))
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.07.06"), player))
    }

    @Test
    fun `a decoder that takes the profile only up to a lower level does not count`() {
        val hd = listOf(decoder(7 to 5))
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.07.06"), hd))
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.07.05"), hd))
    }

    @Test
    fun `a level above the decoder's is not played even when the profile is`() {
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.08.10"), phone))
    }

    @Test
    fun `any one decoder that takes the stream is enough`() {
        val two = listOf(decoder(5 to 9, name = "a"), decoder(7 to 9, name = "b"))
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.07.06"), two))
    }

    @Test
    fun `profile 8 plays Dolby Vision where a decoder takes it, and its base layer where none does`() {
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.08.06"), phone))
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvh1.08.06"), listOf(decoder(5 to 9))))
    }

    @Test
    fun `profile 5 is never played as a base layer, which it does not have`() {
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.05.06"), emptyList()))
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.05.06"), listOf(decoder(8 to 9))))
    }

    @Test
    fun `a device with no Dolby Vision decoder plays profiles 7 and 8 as their base layer`() {
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.07.06"), emptyList()))
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.08.06"), emptyList()))
    }

    @Test
    fun `profile 7 is converted to 8_1 where a decoder takes profile 8 at its level and it can be converted`() {
        assertEquals(VideoRoute.CONVERT_TO_8_1, DolbyVisionFallback.route(stream("dvhe.07.06"), phone) { true })
        assertEquals(VideoRoute.CONVERT_TO_8_1, DolbyVisionFallback.route(stream("dvh1.07.09"), phone) { true })
    }

    @Test
    fun `profile 7 that can't be converted plays its base layer`() {
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.07.06"), phone) { false })
    }

    @Test
    fun `whether profile 7 can be converted is asked only when a decoder would take it as profile 8`() {
        val neverAsked = { error("asked") }
        val profile8AtLevel5 = listOf(decoder(8 to 5))

        assertEquals(
            VideoRoute.BASE_LAYER,
            DolbyVisionFallback.route(stream("dvhe.07.06"), profile8AtLevel5, neverAsked),
        )
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.07.06"), emptyList(), neverAsked))
        assertEquals(
            VideoRoute.AS_IS,
            DolbyVisionFallback.route(stream("dvhe.07.06"), listOf(decoder(7 to 9)), neverAsked),
        )
    }

    @Test
    fun `profiles 8_1 and 5 go as before, whatever can be converted`() {
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.08.06"), phone) { true })
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.05.06"), phone) { true })
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.05.06"), emptyList()) { true })
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.08.06"), emptyList()) { true })
    }

    @Test
    fun `a decoder that reports nothing takes nothing`() {
        assertEquals(VideoRoute.BASE_LAYER, DolbyVisionFallback.route(stream("dvhe.07.06"), listOf(decoder())))
    }

    @Test
    fun `streams without an HEVC base layer are left to Media3`() {
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvav.09.06"), emptyList()))
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dav1.10.06"), emptyList()))
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(stream("dvhe.04.06"), emptyList()))
    }

    @Test
    fun `a stream that is not Dolby Vision is left alone`() {
        assertEquals(VideoRoute.AS_IS, DolbyVisionFallback.route(null, emptyList()))
    }

    @Test
    fun `the codec string gives the codec, profile and level`() {
        assertEquals(DolbyVisionStream(DolbyVisionStream.BaseCodec.HEVC, 7, 6), stream("dvhe.07.06"))
        assertEquals(DolbyVisionStream(DolbyVisionStream.BaseCodec.HEVC, 8, 9), stream("dvh1.08.09"))
        assertEquals(DolbyVisionStream(DolbyVisionStream.BaseCodec.AVC, 9, 4), stream("dvav.09.04"))
        assertNull(
            DolbyVisionStream.of(
                Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H265).setCodecs("hvc1.2.4.L153.B0").build()
            )
        )
        assertNull(DolbyVisionStream.of(Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).build()))
    }

    @Test
    fun `the base layer is the same picture told to the decoder as plain HEVC`() {
        val dolbyVision =
            Format.Builder()
                .setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION)
                .setCodecs("dvhe.07.06")
                .setWidth(3840)
                .setHeight(2160)
                .build()

        val base = DolbyVisionFallback.asBaseLayer(dolbyVision)

        assertEquals(MimeTypes.VIDEO_H265, base.sampleMimeType)
        assertNull(DolbyVisionStream.of(base))
        assertEquals(3840, base.width)
        assertEquals(2160, base.height)
    }
}
