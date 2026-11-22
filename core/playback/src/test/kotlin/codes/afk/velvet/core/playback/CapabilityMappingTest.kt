package codes.afk.velvet.core.playback

import android.media.MediaCodecInfo.CodecProfileLevel
import android.view.Display.HdrCapabilities
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(UnstableApi::class)
class CapabilityMappingTest {
    private val mode = DisplayModeInfo(id = 1, widthPx = 3840, heightPx = 2160, refreshRateHz = 60f)

    private fun reading(
        hdr: List<Int> = emptyList(),
        dolbyVision: List<Int> = emptyList(),
        encodings: List<Int> = emptyList(),
        modes: List<DisplayModeInfo> = listOf(mode),
    ) = ProbeReading(hdr, dolbyVision, encodings, modes, modes.firstOrNull())

    @Test
    fun `every display HDR type maps to its format`() {
        val result =
            mapCapabilities(
                reading(
                    hdr =
                        listOf(
                            HdrCapabilities.HDR_TYPE_HDR10,
                            HdrCapabilities.HDR_TYPE_HDR10_PLUS,
                            HdrCapabilities.HDR_TYPE_HLG,
                            HdrCapabilities.HDR_TYPE_DOLBY_VISION,
                        )
                )
            )
        assertEquals(HdrFormat.entries.toSet(), result.displayHdrFormats)
    }

    @Test
    fun `an unknown HDR type is ignored and an SDR display has none`() {
        assertEquals(
            setOf(HdrFormat.HDR10),
            mapCapabilities(reading(hdr = listOf(99, HdrCapabilities.HDR_TYPE_HDR10))).displayHdrFormats,
        )
        assertEquals(emptySet<HdrFormat>(), mapCapabilities(reading()).displayHdrFormats)
    }

    @Test
    fun `Dolby Vision codec profile constants become profile numbers`() {
        val result =
            mapCapabilities(
                reading(
                    dolbyVision =
                        listOf(
                            CodecProfileLevel.DolbyVisionProfileDvheStn,
                            CodecProfileLevel.DolbyVisionProfileDvheDtb,
                            CodecProfileLevel.DolbyVisionProfileDvheSt,
                            CodecProfileLevel.DolbyVisionProfileDvavSe,
                            CodecProfileLevel.DolbyVisionProfileDvav110,
                            CodecProfileLevel.DolbyVisionProfileDvheStn,
                        )
                )
            )
        assertEquals(setOf(5, 7, 8, 9, 10), result.dolbyVisionDecoderProfiles)
    }

    @Test
    fun `every passthrough encoding maps to its format`() {
        val result =
            mapCapabilities(
                reading(
                    encodings =
                        listOf(
                            C.ENCODING_AC3,
                            C.ENCODING_E_AC3,
                            C.ENCODING_E_AC3_JOC,
                            C.ENCODING_DOLBY_TRUEHD,
                            C.ENCODING_DTS,
                            C.ENCODING_DTS_HD,
                            C.ENCODING_DTS_UHD_P2,
                        )
                )
            )
        assertEquals(PassthroughFormat.entries.toSet(), result.passthroughFormats)
    }

    @Test
    fun `only reported encodings count and PCM is not passthrough`() {
        val result = mapCapabilities(reading(encodings = listOf(C.ENCODING_AC3, C.ENCODING_PCM_16BIT)))
        assertEquals(setOf(PassthroughFormat.AC3), result.passthroughFormats)
    }

    @Test
    fun `display modes and the current mode are carried over`() {
        val other = mode.copy(id = 2, refreshRateHz = 24f)
        val result = mapCapabilities(ProbeReading(emptyList(), emptyList(), emptyList(), listOf(mode, other), other))
        assertEquals(listOf(mode, other), result.displayModes)
        assertEquals(other, result.currentDisplayMode)
    }
}
