package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class DeviceFactsTest {
    @Test
    fun `the model is named with its brand unless it names it already`() {
        assertEquals("POCO 22021211RG", DeviceFacts.modelName("POCO", "22021211RG"))
        assertEquals("Amazon AFTKA", DeviceFacts.modelName("amazon", "AFTKA"))
        assertEquals("Google Pixel 9", DeviceFacts.modelName("google", "Pixel 9"))
        assertEquals("Xiaomi 14", DeviceFacts.modelName("Xiaomi", "Xiaomi 14"))
        assertEquals("Mi Box S", DeviceFacts.modelName("", "Mi Box S"))
    }

    @Test
    fun `the device's facts carry the Media3 version Velvet plays with`() {
        assertEquals(androidx.media3.common.MediaLibraryInfo.VERSION, DeviceFacts.current.media3Version)
    }

    private fun decoder(name: String, mime: String, hardware: Boolean) =
        MediaCodecInfo.newInstance(name, mime, mime, null, hardware, !hardware, hardware, false, false)

    @Test
    fun `a decoder is hardware or software as the codec list says, under its own codec or the base layer's`() {
        val asked = mutableListOf<String>()
        val list =
            mapOf(
                MimeTypes.VIDEO_H265 to listOf(decoder("c2.qti.hevc.decoder", MimeTypes.VIDEO_H265, true)),
                MimeTypes.VIDEO_H264 to listOf(decoder("c2.android.avc.decoder", MimeTypes.VIDEO_H264, false)),
            )
        val hardware = DecoderHardware { mime -> list[mime].orEmpty().also { asked += mime } }
        val dolbyVision =
            Format.Builder().setSampleMimeType(MimeTypes.VIDEO_DOLBY_VISION).setCodecs("dvhe.08.06").build()
        val avc = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).build()

        assertTrue(hardware.of("c2.qti.hevc.decoder", dolbyVision)!!)
        assertFalse(hardware.of("c2.android.avc.decoder", avc)!!)
        assertNull(hardware.of("c2.unknown.decoder", avc))
        val before = asked.size
        hardware.of("c2.unknown.decoder", avc)
        assertEquals("the last answer is kept", before, asked.size)
    }
}
