package codes.afk.velvet.core.playback

import android.content.Intent
import android.hardware.display.DisplayManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaCodecInfo.CodecCapabilities
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaFormat
import android.view.Display
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.MediaCodecInfoBuilder
import org.robolectric.shadows.ShadowMediaCodecList

/** The reader's logic is where each reading comes from; turning readings into types has its own tests. */
@RunWith(RobolectricTestRunner::class)
class DeviceCapabilitiesReaderTest {
    private val context = RuntimeEnvironment.getApplication()

    @After fun resetCodecs() = ShadowMediaCodecList.reset()

    private fun TestScope.reader() = DeviceCapabilitiesReader(context, StandardTestDispatcher(testScheduler))

    @Test
    fun `a device with nothing special reports nothing special but still has a display mode`() = runTest {
        val result = reader().read()
        assertEquals(emptySet<HdrFormat>(), result.displayHdrFormats)
        assertEquals(emptySet<Int>(), result.dolbyVisionDecoderProfiles)
        assertEquals(emptySet<PassthroughFormat>(), result.passthroughFormats)
        assertNotNull(result.currentDisplayMode)
    }

    @Test
    fun `the display's HDR types come from its capabilities`() = runTest {
        val display = context.getSystemService(DisplayManager::class.java).getDisplay(0)
        shadowOf(display)
            .setDisplayHdrCapabilities(
                0,
                1000f,
                500f,
                0.1f,
                Display.HdrCapabilities.HDR_TYPE_HDR10,
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION,
            )
        assertEquals(setOf(HdrFormat.HDR10, HdrFormat.DOLBY_VISION), reader().read().displayHdrFormats)
    }

    @Test
    fun `Dolby Vision decoder profiles come from the codec list`() = runTest {
        val capabilities =
            MediaCodecInfoBuilder.CodecCapabilitiesBuilder.newBuilder()
                .setMediaFormat(MediaFormat.createVideoFormat("video/dolby-vision", 3840, 2160))
                .setIsEncoder(false)
                .setColorFormats(intArrayOf(CodecCapabilities.COLOR_FormatSurface))
                .setProfileLevels(
                    arrayOf(
                        CodecProfileLevel().apply { profile = CodecProfileLevel.DolbyVisionProfileDvheStn },
                        CodecProfileLevel().apply { profile = CodecProfileLevel.DolbyVisionProfileDvheSt },
                    )
                )
                .build()
        ShadowMediaCodecList.addCodec(
            MediaCodecInfoBuilder.newBuilder()
                .setName("c2.test.dolby")
                .setIsEncoder(false)
                .setCapabilities(capabilities)
                .build()
        )
        assertEquals(setOf(5, 8), reader().read().dolbyVisionDecoderProfiles)
    }

    @Test
    fun `passthrough formats come from the audio output's reported encodings`() = runTest {
        @Suppress("DEPRECATION") // The HDMI plug broadcast is sticky; Robolectric has no other way to publish it.
        context.sendStickyBroadcast(
            Intent(AudioManager.ACTION_HDMI_AUDIO_PLUG)
                .putExtra(AudioManager.EXTRA_AUDIO_PLUG_STATE, 1)
                .putExtra(
                    AudioManager.EXTRA_ENCODINGS,
                    intArrayOf(AudioFormat.ENCODING_AC3, AudioFormat.ENCODING_E_AC3_JOC),
                )
                .putExtra(AudioManager.EXTRA_MAX_CHANNEL_COUNT, 8)
        )
        val formats = reader().read().passthroughFormats
        assertEquals(setOf(PassthroughFormat.AC3, PassthroughFormat.EAC3_JOC), formats)
    }
}
