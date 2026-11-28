package codes.afk.velvet.core.playback

import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.ImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.shadows.AudioProfileBuilder
import org.robolectric.util.ReflectionHelpers

/** The device the sound plays on, as Velvet's mix down reads it: its kind and the most channels it takes. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PlaybackAudioTest {
    private val context = RuntimeEnvironment.getApplication()

    // An output device with a profile of [masks], as a USB headset's descriptors give it. Robolectric's builder keeps
    // only the profiles, so the port's own masks and its role, which the system fills from them and from which
    // AudioDeviceInfo counts the channels, are set here as the system sets them.
    private fun playsOn(type: Int, vararg masks: Int) {
        val profile =
            AudioProfileBuilder.newBuilder()
                .setFormat(AudioFormat.ENCODING_PCM_16BIT)
                .setSamplingRates(intArrayOf(48_000))
                .setChannelMasks(masks)
                .setChannelIndexMasks(intArrayOf())
                .build()
        val device = AudioDeviceInfoBuilder.newBuilder().setType(type).setProfiles(listOf(profile)).build()
        val port = ReflectionHelpers.getField<Any>(device, "mPort")
        ReflectionHelpers.setField(port, "mRole", ROLE_SINK)
        ReflectionHelpers.setField(port, "mChannelMasks", masks)
        ReflectionHelpers.setField(port, "mChannelIndexMasks", intArrayOf())
        shadowOf(context.getSystemService(AudioManager::class.java))
            .setAudioDevicesForAttributes(PlaybackAudio.attributes.platformAudioAttributes, ImmutableList.of(device))
    }

    @Test
    fun `a USB 7_1 headset is seen with its eight channels, so Velvet leaves 7_1 to it`() {
        playsOn(
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.CHANNEL_OUT_7POINT1_SURROUND,
        )

        val device = PlaybackAudio.outputDevice(context)

        assertEquals(OutputDevice(AudioDevice.USB, 8), device)
        assertNull(mixDownChannels(8, device?.maxChannels, false, false, false, television = false))
    }

    @Test
    fun `a phone's speaker takes two, so Velvet mixes 5_1 down for it`() {
        playsOn(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.CHANNEL_OUT_STEREO)

        val device = PlaybackAudio.outputDevice(context)

        assertEquals(OutputDevice(AudioDevice.SPEAKER, 2), device)
        assertEquals(Downmix.STEREO, mixDownChannels(6, device?.maxChannels, false, false, false, television = false))
    }

    @Test
    @Config(sdk = [32])
    fun `before Android 13 the system doesn't say`() {
        assertNull(PlaybackAudio.outputDevice(context))
    }

    private companion object {
        // AudioPort.ROLE_SINK, which the SDK hides.
        const val ROLE_SINK = 2
    }
}
