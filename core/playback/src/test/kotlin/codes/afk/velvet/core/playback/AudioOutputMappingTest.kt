package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * What comes out of a decoder, as the stats read it (#96): the output's speakers named from its channel mask, a phone's
 * own Dolby decoder handing its system every channel it rendered (7.1.4 from an Atmos track), and the ways out that
 * were already right left as they were.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class AudioOutputMappingTest {
    private fun audio(
        mime: String,
        channels: Int,
        output: Int?,
        decoder: String? = null,
        mask: Int? = null,
        device: Int? = null,
    ) =
        DiagnosticsMapping.audio(
            Format.Builder().setSampleMimeType(mime).setChannelCount(channels).setSampleRate(48_000).build(),
            output,
            decoder,
            mask,
            device,
        )

    @Test
    fun `a phone's own Dolby decoder rendering an Atmos track to 12 channels hands the system all of them, 7_1_4`() {
        // The motorola signature (#96): E-AC-3 JOC 5.1 in, 7.1.4 out of `c2.dolby.eac3.decoder`, stereo speakers.
        val atmos =
            audio(
                MimeTypes.AUDIO_E_AC3_JOC,
                6,
                C.ENCODING_PCM_FLOAT,
                decoder = "c2.dolby.eac3.decoder",
                mask = AudioFormat.CHANNEL_OUT_7POINT1POINT4,
                device = 2,
            )

        assertEquals(12, atmos.outputChannels)
        assertEquals(Downmixer.SYSTEM_PROCESSING, atmos.mixedDownBy)
        assertEquals("7.1.4", atmos.outputLayout)
        assertTrue("12 out of a 5.1 bed", atmos.widerThanTrack)
        assertTrue(atmos.isDolbyDecoder)
        assertFalse(atmos.isFfmpeg)
    }

    @Test
    fun `the same decoder on an ordinary 5_1 track hands the system its 5_1, the bed and no more`() {
        val surround =
            audio(
                MimeTypes.AUDIO_E_AC3,
                6,
                C.ENCODING_PCM_16BIT,
                decoder = "c2.dolby.eac3.decoder",
                mask = AudioFormat.CHANNEL_OUT_5POINT1,
                device = 2,
            )

        assertEquals(6, surround.outputChannels)
        assertEquals(Downmixer.SYSTEM_PROCESSING, surround.mixedDownBy)
        assertEquals("5.1", surround.outputLayout)
        assertFalse(surround.widerThanTrack)
    }

    @Test
    fun `a plain platform decoder's 5_1 and FFmpeg's mixed by Velvet are told as they were`() {
        val platform =
            audio(
                MimeTypes.AUDIO_E_AC3,
                6,
                C.ENCODING_PCM_16BIT,
                decoder = "c2.android.eac3.decoder",
                mask = AudioFormat.CHANNEL_OUT_5POINT1,
                device = 2,
            )
        val ffmpeg =
            DiagnosticsMapping.audio(
                Format.Builder().setSampleMimeType(MimeTypes.AUDIO_E_AC3_JOC).setChannelCount(6).build(),
                C.ENCODING_PCM_FLOAT,
                "ffmpegLavc61.19.100-eac3",
                AudioFormat.CHANNEL_OUT_STEREO,
                deviceChannels = 2,
                mixedByVelvet = true,
            )

        assertEquals(Downmixer.SYSTEM, platform.mixedDownBy)
        assertEquals(2, platform.outputChannels)
        assertFalse(platform.isDolbyDecoder)
        assertEquals(Downmixer.VELVET, ffmpeg.mixedDownBy)
        assertEquals("stereo", ffmpeg.outputLayout)
        assertFalse("FFmpeg plays the bed alone", ffmpeg.widerThanTrack)
    }

    @Test
    fun `an output's speakers are named from its channel mask, heights after the low frequencies`() {
        val layouts =
            mapOf(
                AudioFormat.CHANNEL_OUT_MONO to "mono",
                AudioFormat.CHANNEL_OUT_STEREO to "stereo",
                AudioFormat.CHANNEL_OUT_5POINT1 to "5.1",
                AudioFormat.CHANNEL_OUT_7POINT1_SURROUND to "7.1",
                AudioFormat.CHANNEL_OUT_5POINT1POINT2 to "5.1.2",
                AudioFormat.CHANNEL_OUT_5POINT1POINT4 to "5.1.4",
                AudioFormat.CHANNEL_OUT_7POINT1POINT2 to "7.1.2",
                AudioFormat.CHANNEL_OUT_7POINT1POINT4 to "7.1.4",
            )
        layouts.forEach { (mask, name) -> assertEquals(name, DiagnosticsMapping.speakerLayout(mask)) }
    }

    @Test
    fun `passed-through sound has no layout of its own to name`() {
        val passthrough =
            audio(MimeTypes.AUDIO_E_AC3_JOC, 6, C.ENCODING_E_AC3_JOC, mask = AudioFormat.CHANNEL_OUT_5POINT1)

        assertNull(passthrough.outputLayout)
        assertFalse(passthrough.widerThanTrack)
    }
}
