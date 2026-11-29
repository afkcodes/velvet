package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.AudioDevice
import codes.afk.velvet.core.playback.AudioDiagnostics
import codes.afk.velvet.core.playback.AudioOutputDetails
import codes.afk.velvet.core.playback.AudioTrackDetails
import codes.afk.velvet.core.playback.Downmixer
import codes.afk.velvet.core.playback.PlaybackDiagnostics
import codes.afk.velvet.core.playback.TrackPlace
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The sound's way out in the stats, for each way a phone plays a Dolby Digital Plus track (#96): the phone's own Dolby
 * decoder rendering an Atmos track to 7.1.4 for its Dolby processing, the same decoder on an ordinary 5.1 track, a
 * plain platform decoder, and the POCO's FFmpeg with Velvet's own mix down, whose words stay as they were.
 */
class AudioWayOutTest {
    private val atmosTrack = AudioTrackDetails("English", null, "Dolby Digital Plus", true, null, TrackPlace(1, 2))
    private val surroundTrack = atmosTrack.copy(atmos = false)

    /** The motorola signature's: `c2.dolby.eac3.decoder` gives 12 channels, which the system's Dolby Atmos plays. */
    private val dolbyAtmos =
        AudioDiagnostics(
            codec = "E-AC-3 JOC",
            channels = 6,
            sampleRateHz = 48_000,
            isPassthrough = false,
            outputEncoding = "PCM float",
            decoderName = "c2.dolby.eac3.decoder",
            outputChannels = 12,
            mixedDownBy = Downmixer.SYSTEM_PROCESSING,
            outputLayout = "7.1.4",
            widerThanTrack = true,
            track = atmosTrack,
            output = AudioOutputDetails(48_000, 12, offload = false, tunneling = false),
            device = AudioDevice.SPEAKER,
        )

    private fun audio(audio: AudioDiagnostics) = statsOf(PlaybackDiagnostics(audio = audio)).section("Audio")

    @Test
    fun `the phone's Dolby decoder rendering Atmos says Atmos and the 7_1_4 it hands the system`() {
        val rows = audio(dolbyAtmos)

        assertEquals(
            "Dolby Digital Plus Atmos → the device's Dolby decoder → 7.1.4, played by the system",
            rows["Way out"],
        )
        assertEquals("PCM float · 48 kHz · 7.1.4", rows["Output"])
        assertEquals("c2.dolby.eac3.decoder · platform", rows["Decoder"])
    }

    @Test
    fun `an Atmos track whose title says so, carried as plain E-AC-3, is named Atmos too`() {
        val plain = dolbyAtmos.copy(codec = "E-AC-3", track = atmosTrack.copy(codecName = null))

        assertEquals("E-AC-3 Atmos → the device's Dolby decoder → 7.1.4, played by the system", audio(plain)["Way out"])
    }

    @Test
    fun `the same decoder on an ordinary 5_1 track hands the system the 5_1, and never says stereo`() {
        val surround =
            dolbyAtmos.copy(
                codec = "E-AC-3",
                outputChannels = 6,
                outputLayout = "5.1",
                widerThanTrack = false,
                track = surroundTrack,
                output = AudioOutputDetails(48_000, 6, offload = false, tunneling = false),
            )

        assertEquals("E-AC-3 5.1 → the device's Dolby decoder → 5.1, played by the system", audio(surround)["Way out"])
        assertEquals("PCM float · 48 kHz · 5.1", audio(surround)["Output"])
    }

    @Test
    fun `a plain platform decoder's 5_1 mixed down by the system says so, as it did`() {
        val platform =
            dolbyAtmos.copy(
                codec = "E-AC-3",
                decoderName = "c2.android.eac3.decoder",
                outputChannels = 2,
                mixedDownBy = Downmixer.SYSTEM,
                outputLayout = "5.1",
                widerThanTrack = false,
                track = surroundTrack,
                output = AudioOutputDetails(48_000, 6, offload = false, tunneling = false),
            )

        assertEquals("E-AC-3 5.1 → platform decoder → stereo, mixed by the system", audio(platform)["Way out"])
    }

    @Test
    fun `the POCO's FFmpeg plays an Atmos track's bed, mixed by Velvet, in the words it always had`() {
        val ffmpeg =
            dolbyAtmos.copy(
                decoderName = "ffmpegLavc61.19.100-eac3",
                outputChannels = 2,
                mixedDownBy = Downmixer.VELVET,
                outputLayout = "stereo",
                widerThanTrack = false,
                output = AudioOutputDetails(48_000, 2, offload = false, tunneling = false),
            )

        assertEquals("E-AC-3 JOC 5.1 → FFmpeg → stereo, mixed by Velvet", audio(ffmpeg)["Way out"])
        assertEquals("PCM float · 48 kHz · stereo", audio(ffmpeg)["Output"])
    }

    @Test
    fun `sent on to a receiver it says so, Atmos or not`() {
        val passthrough =
            dolbyAtmos.copy(
                isPassthrough = true,
                outputEncoding = "E-AC-3 JOC",
                decoderName = null,
                outputChannels = null,
                mixedDownBy = null,
                outputLayout = null,
                widerThanTrack = false,
                output = AudioOutputDetails(48_000, 6, offload = false, tunneling = false),
            )

        assertEquals("E-AC-3 JOC 5.1 → sent to the receiver as E-AC-3 JOC", audio(passthrough)["Way out"])
        assertEquals("E-AC-3 JOC · 48 kHz · 5.1 · passthrough", audio(passthrough)["Output"])
    }
}
