package codes.afk.velvet.core.playback

import android.media.AudioFormat
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class TrackMappingTest {
    private val place = TrackPlace(2, 6)

    private fun audio(mime: String, label: String? = null, pcm: Int = Format.NO_VALUE) =
        Format.Builder().setSampleMimeType(mime).setLanguage("en").setLabel(label).setPcmEncoding(pcm).build()

    @Test
    fun `the host of a link is all that is kept, never its credentials, port, path, query or fragment`() {
        val link = "https://user:secret@cdn.Example.net:8443/dl/abc123token/Movie.2023.mkv?key=debridkey#t=10"

        assertEquals("cdn.example.net", TrackMapping.hostOf(link))
        assertEquals("cdn.example.net", TrackMapping.hostOf("https://cdn.example.net?token=x"))
        assertEquals("[2001:db8::1]", TrackMapping.hostOf("http://[2001:db8::1]:8080/file.mkv"))
        assertNull(TrackMapping.hostOf("not a link"))
        assertNull(TrackMapping.hostOf("file:///sdcard/movie.mkv"))
    }

    @Test
    fun `containers are named in words`() {
        assertEquals("Matroska", TrackMapping.containerName(MimeTypes.VIDEO_MATROSKA))
        assertEquals("WebM", TrackMapping.containerName(MimeTypes.VIDEO_WEBM))
        assertEquals("MP4", TrackMapping.containerName(MimeTypes.VIDEO_MP4))
        assertEquals("MPEG-TS", TrackMapping.containerName(MimeTypes.VIDEO_MP2T))
        assertNull(TrackMapping.containerName("video/x-unknown"))
        assertNull(TrackMapping.containerName(null))
    }

    @Test
    fun `Atmos is named for E-AC-3 JOC, and for E-AC-3 or TrueHD whose title says so`() {
        val joc = TrackMapping.audioTrack(audio(MimeTypes.AUDIO_E_AC3_JOC), place, Locale.ENGLISH)
        val trueHd = TrackMapping.audioTrack(audio(MimeTypes.AUDIO_TRUEHD, "TrueHD Atmos 7.1"), place, Locale.ENGLISH)
        val plain = TrackMapping.audioTrack(audio(MimeTypes.AUDIO_TRUEHD, "TrueHD 7.1"), place, Locale.ENGLISH)

        assertTrue(joc.atmos)
        assertEquals("Dolby Digital Plus", joc.codecName)
        assertTrue(trueHd.atmos)
        assertEquals("Dolby TrueHD", trueHd.codecName)
        assertEquals("TrueHD Atmos 7.1", trueHd.title)
        assertFalse(plain.atmos)
        assertFalse(TrackMapping.audioTrack(audio(MimeTypes.AUDIO_AAC, "Atmos"), place, Locale.ENGLISH).atmos)
    }

    @Test
    fun `an audio track says its language, its place and, for PCM, its depth`() {
        val pcm = TrackMapping.audioTrack(audio(MimeTypes.AUDIO_RAW, pcm = C.ENCODING_PCM_24BIT), place, Locale.ENGLISH)

        assertEquals("English", pcm.language)
        assertEquals(place, pcm.place)
        assertEquals(24, pcm.bitDepth)
        assertNull(TrackMapping.audioTrack(audio(MimeTypes.AUDIO_AC3), null, Locale.ENGLISH).bitDepth)
    }

    @Test
    fun `the audio output says its rate, channels, offload and tunneling`() {
        val config =
            AudioSink.AudioTrackConfig(C.ENCODING_PCM_16BIT, 48_000, AudioFormat.CHANNEL_OUT_5POINT1, false, true, 0)

        assertEquals(AudioOutputDetails(48_000, 6, offload = true, tunneling = false), TrackMapping.audioOutput(config))
    }

    @Test
    fun `a subtitle track is worded as the picker words it, and an add-on's is told from the file's own`() {
        val pgs = Format.Builder().setId("5").setSampleMimeType(MimeTypes.APPLICATION_PGS).setLanguage("fr").build()
        val addOn =
            Format.Builder()
                .setId("opensubtitles-123")
                .setSampleMimeType(MimeTypes.APPLICATION_SUBRIP)
                .setLanguage("en")
                .setLabel("SDH")
                .build()
        val ids = setOf("opensubtitles-123")

        val embedded = TrackMapping.subtitle(pgs, TrackPlace(3, 24), ids, Locale.ENGLISH)
        val external = TrackMapping.subtitle(addOn, TrackPlace(24, 24), ids, Locale.ENGLISH)

        assertEquals("French · PGS", embedded.label)
        assertFalse(embedded.external)
        assertEquals(TrackPlace(3, 24), embedded.place)
        assertEquals("English · SDH · SRT", external.label)
        assertTrue(external.external)
    }
}
