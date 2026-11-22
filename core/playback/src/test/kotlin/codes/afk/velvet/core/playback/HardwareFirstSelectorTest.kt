package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(UnstableApi::class)
class HardwareFirstSelectorTest {
    private fun decoder(name: String, softwareOnly: Boolean) =
        MediaCodecInfo.newInstance(
            name,
            MimeTypes.VIDEO_H265,
            MimeTypes.VIDEO_H265,
            /* capabilities= */ null,
            /* hardwareAccelerated= */ !softwareOnly,
            softwareOnly,
            /* vendor= */ !softwareOnly,
            /* forceDisableAdaptive= */ false,
            /* forceSecure= */ false,
        )

    private fun names(decoders: List<MediaCodecInfo>) = decoders.map { it.name }

    @Test
    fun `software decoders move behind hardware ones and each group keeps its order`() {
        val platformOrder =
            listOf(decoder("sw-1", true), decoder("hw-1", false), decoder("sw-2", true), decoder("hw-2", false))
        assertEquals(listOf("hw-1", "hw-2", "sw-1", "sw-2"), names(HardwareFirstSelector.hardwareFirst(platformOrder)))
    }

    @Test
    fun `a list that is already in order stays as it is`() {
        val ordered = listOf(decoder("hw", false), decoder("sw", true))
        assertEquals(listOf("hw", "sw"), names(HardwareFirstSelector.hardwareFirst(ordered)))
    }

    @Test
    fun `an empty list stays empty`() {
        assertEquals(emptyList<MediaCodecInfo>(), HardwareFirstSelector.hardwareFirst(emptyList()))
    }
}
