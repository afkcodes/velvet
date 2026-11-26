package codes.afk.velvet.core.playback

import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import android.view.Display
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo as Media3CodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import codes.afk.velvet.core.model.DolbyVisionPlayback
import codes.afk.velvet.core.model.DolbyVisionProfile
import codes.afk.velvet.core.model.DynamicRange
import codes.afk.velvet.core.model.PlaybackCapabilities
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.VideoCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.MediaCodecInfoBuilder
import org.robolectric.shadows.ShadowDisplayManager
import org.robolectric.shadows.ShadowDisplayManager.ModeBuilder

/** What the device does with a release's traits, from fake decoder lists and a fake display. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class DevicePlaybackCapabilitiesTest {
    private val context = RuntimeEnvironment.getApplication()

    // Media3 keeps what it learned of the codec list for the whole run, so the decoders come from a selector of our
    // own.
    private val decoders = mutableMapOf<String, MutableList<Media3CodecInfo>>()

    private val selector =
        object : MediaCodecSelector {
            override fun getDecoderInfos(mimeType: String, secure: Boolean, tunneling: Boolean) =
                decoders[mimeType].orEmpty().sortedBy { it.softwareOnly }
        }

    private fun decoder(
        name: String,
        mime: String,
        vararg levels: Pair<Int, Int>,
        software: Boolean = false,
        size: Pair<Int, Int> = 3840 to 2160,
    ) {
        val capabilities =
            MediaCodecInfoBuilder.CodecCapabilitiesBuilder.newBuilder()
                .setMediaFormat(MediaFormat.createVideoFormat(mime, size.first, size.second))
                .setIsEncoder(false)
                .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatSurface))
                .setProfileLevels(
                    levels
                        .map { (profile, level) ->
                            CodecProfileLevel().apply {
                                this.profile = profile
                                this.level = level
                            }
                        }
                        .toTypedArray()
                )
                .build()
        decoders
            .getOrPut(mime) { mutableListOf() }
            .add(
                Media3CodecInfo.newInstance(
                    name,
                    mime,
                    mime,
                    capabilities,
                    /* hardwareAccelerated= */ !software,
                    /* softwareOnly= */ software,
                    /* vendor= */ !software,
                    /* forceDisableAdaptive= */ false,
                    /* forceSecure= */ false,
                )
            )
    }

    // libdovi loads on a phone or a TV; on the JVM running these tests it doesn't, so whether it does is given.
    private fun device(libdoviLoads: Boolean = true): PlaybackCapabilities =
        deviceCapabilities(context, selector) { libdoviLoads }

    private fun showScreen(vararg hdrTypes: Int) {
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(0)
        shadowOf(display).setDisplayHdrCapabilities(0, 1000f, 500f, 0.1f, *hdrTypes)
    }

    /** The Snapdragon 870's Dolby Vision decoder: profiles 5 and 8, not 7. */
    private fun phoneDolbyVision() =
        decoder(
            "c2.dolby.decoder.hevc",
            "video/dolby-vision",
            CodecProfileLevel.DolbyVisionProfileDvheStn to CodecProfileLevel.DolbyVisionLevelUhd60,
            CodecProfileLevel.DolbyVisionProfileDvheSt to CodecProfileLevel.DolbyVisionLevelUhd60,
        )

    @Test
    fun `a phone whose decoder takes 5 and 8 plays profile 7 as Dolby Vision, converted to 8_1`() {
        phoneDolbyVision()
        val phone = device()

        assertEquals(DolbyVisionPlayback.DolbyVision, phone.dolbyVision(DolbyVisionProfile.Profile5))
        assertEquals(DolbyVisionPlayback.DolbyVision, phone.dolbyVision(DolbyVisionProfile.Profile8))
        assertEquals(DolbyVisionPlayback.DolbyVision, phone.dolbyVision(DolbyVisionProfile.Profile7))
    }

    @Test
    fun `where libdovi doesn't load, profile 7 plays its base layer, and it is asked only about profile 7`() {
        phoneDolbyVision()
        var asked = 0
        val phone =
            deviceCapabilities(context, selector) {
                asked++
                false
            }

        assertEquals(DolbyVisionPlayback.DolbyVision, phone.dolbyVision(DolbyVisionProfile.Profile8))
        assertEquals(0, asked)
        assertEquals(DolbyVisionPlayback.BaseLayer, phone.dolbyVision(DolbyVisionProfile.Profile7))
        assertEquals(DolbyVisionPlayback.BaseLayer, phone.dolbyVision(DolbyVisionProfile.Profile7))
        assertEquals(1, asked)
    }

    @Test
    fun `a device with a decoder for profile 7 plays it as Dolby Vision`() {
        decoder(
            "c2.dolby.decoder.hevc",
            "video/dolby-vision",
            CodecProfileLevel.DolbyVisionProfileDvheDtb to CodecProfileLevel.DolbyVisionLevelUhd60,
        )

        assertEquals(DolbyVisionPlayback.DolbyVision, device().dolbyVision(DolbyVisionProfile.Profile7))
    }

    @Test
    fun `a device with no Dolby Vision decoder plays 7 and 8 as base layers and not 5 at all`() {
        val bare = device()

        assertEquals(DolbyVisionPlayback.BaseLayer, bare.dolbyVision(DolbyVisionProfile.Profile7))
        assertEquals(DolbyVisionPlayback.BaseLayer, bare.dolbyVision(DolbyVisionProfile.Profile8))
        assertEquals(DolbyVisionPlayback.None, bare.dolbyVision(DolbyVisionProfile.Profile5))
    }

    @Test
    fun `the screen shows what its HDR capabilities list`() {
        showScreen(Display.HdrCapabilities.HDR_TYPE_HDR10, Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION)
        val screen = device()

        assertTrue(screen.showsHdr(DynamicRange.Hdr10))
        assertTrue(screen.showsHdr(DynamicRange.DolbyVision))
        assertFalse(screen.showsHdr(DynamicRange.Hdr10Plus))
    }

    @Test
    fun `an SDR screen shows no HDR`() {
        val screen = device()

        DynamicRange.entries.forEach { assertFalse(it.name, screen.showsHdr(it)) }
    }

    @Test
    fun `a hardware decoder sets the codec's maximum size`() {
        decoder(
            "c2.qti.hevc.decoder",
            "video/hevc",
            CodecProfileLevel.HEVCProfileMain10 to CodecProfileLevel.HEVCMainTierLevel51,
        )
        val phone = device()

        assertTrue(phone.decodes(VideoCodec.Hevc, Resolution.Uhd))
        assertTrue(phone.decodes(VideoCodec.Hevc, Resolution.FullHd))
        assertFalse(phone.decodes(VideoCodec.Hevc, Resolution.EightK))
    }

    @Test
    fun `a decoder that advertises 8K decodes 8K`() {
        decoder(
            "c2.hw.hevc.decoder",
            "video/hevc",
            CodecProfileLevel.HEVCProfileMain10 to CodecProfileLevel.HEVCMainTierLevel61,
            size = 7680 to 4320,
        )
        val tv = device()

        assertTrue(tv.decodes(VideoCodec.Hevc, Resolution.EightK))
        assertTrue(tv.decodes(VideoCodec.Hevc, Resolution.Uhd))
        assertFalse(tv.decodes(VideoCodec.Avc, Resolution.EightK))
    }

    @Test
    fun `a decoder that stops at Full HD does not decode 4K`() {
        decoder(
            "c2.hw.hevc.decoder",
            "video/hevc",
            CodecProfileLevel.HEVCProfileMain to CodecProfileLevel.HEVCMainTierLevel41,
            size = 1920 to 1080,
        )
        val tv = device()

        assertFalse(tv.decodes(VideoCodec.Hevc, Resolution.Uhd))
        assertTrue(tv.decodes(VideoCodec.Hevc, Resolution.FullHd))
    }

    @Test
    fun `a codec with no decoder does not play, and one with only a software decoder plays up to Full HD`() {
        decoder(
            "c2.android.av1.decoder",
            "video/av01",
            CodecProfileLevel.AV1ProfileMain8 to CodecProfileLevel.AV1Level51,
            software = true,
        )
        val phone = device()

        assertFalse(phone.decodes(VideoCodec.Hevc, Resolution.Sd))
        assertTrue(phone.decodes(VideoCodec.Av1, Resolution.FullHd))
        assertFalse(phone.decodes(VideoCodec.Av1, Resolution.Uhd))
    }

    @Test
    fun `the screen's height is the short side of its largest mode`() {
        val phone = listOf(DisplayModeInfo(1, 1080, 2400, 120f), DisplayModeInfo(2, 1080, 2400, 60f))
        val tvAt1080 = listOf(DisplayModeInfo(1, 1920, 1080, 60f), DisplayModeInfo(2, 3840, 2160, 23.976f))

        assertEquals(1080, screenHeightOf(phone))
        assertEquals(2160, screenHeightOf(tvAt1080))
        assertEquals(null, screenHeightOf(emptyList()))
    }

    @Test
    fun `the device's screen height is read from its display's modes`() {
        ShadowDisplayManager.setSupportedModes(
            Display.DEFAULT_DISPLAY,
            ModeBuilder.modeBuilder(0).setWidth(1080).setHeight(2400).setRefreshRate(120f).build(),
            ModeBuilder.modeBuilder(1).setWidth(1080).setHeight(2400).setRefreshRate(60f).build(),
        )

        assertEquals(1080, device().screenHeight())
    }
}
