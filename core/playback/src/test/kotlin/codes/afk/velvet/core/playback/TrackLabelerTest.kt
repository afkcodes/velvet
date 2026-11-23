package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class TrackLabelerTest {
    private val id = TrackId(1, 0)

    private fun audio(
        mime: String,
        channels: Int,
        language: String? = "eng",
        label: String? = null,
        roleFlags: Int = 0,
        selected: Boolean = false,
    ) =
        TrackLabeler.audio(
            Format.Builder()
                .setSampleMimeType(mime)
                .setChannelCount(channels)
                .setLanguage(language)
                .setLabel(label)
                .setRoleFlags(roleFlags)
                .build(),
            id,
            selected,
            Locale.ENGLISH,
        )

    private fun subtitle(
        mime: String,
        language: String? = "eng",
        label: String? = null,
        selectionFlags: Int = 0,
        roleFlags: Int = 0,
        codecs: String? = null,
    ) =
        TrackLabeler.subtitle(
            Format.Builder()
                .setSampleMimeType(mime)
                .setCodecs(codecs)
                .setLanguage(language)
                .setLabel(label)
                .setSelectionFlags(selectionFlags)
                .setRoleFlags(roleFlags)
                .build(),
            id,
            isSelected = false,
            Locale.ENGLISH,
        )

    @Test
    fun `an E-AC-3 JOC track is labelled Atmos`() {
        val option = audio(MimeTypes.AUDIO_E_AC3_JOC, 6)
        assertEquals("English · Dolby Digital Plus 5.1 · Atmos", option.label)
        assertTrue(option.isAtmos)
    }

    @Test
    fun `a plain E-AC-3 track is not Atmos`() {
        val option = audio(MimeTypes.AUDIO_E_AC3, 6)
        assertEquals("English · Dolby Digital Plus 5.1", option.label)
        assertFalse(option.isAtmos)
    }

    @Test
    fun `E-AC-3 is Atmos when the track title says so, as MKV files do`() {
        assertTrue(audio(MimeTypes.AUDIO_E_AC3, 6, label = "DD+ 7.1 ATMOS").isAtmos)
    }

    @Test
    fun `TrueHD is Atmos when the track title says so`() {
        val option = audio(MimeTypes.AUDIO_TRUEHD, 8, label = "TrueHD Atmos 7.1")
        assertEquals("English · Dolby TrueHD 7.1 · Atmos", option.label)
        assertTrue(option.isAtmos)
        assertFalse(audio(MimeTypes.AUDIO_TRUEHD, 8).isAtmos)
    }

    @Test
    fun `Atmos in the title of an AAC track is not believed`() {
        assertFalse(audio(MimeTypes.AUDIO_AAC, 2, label = "Atmos").isAtmos)
    }

    @Test
    fun `channel counts read as layouts`() {
        assertEquals("English · AAC 1.0", audio(MimeTypes.AUDIO_AAC, 1).label)
        assertEquals("English · AAC 2.0", audio(MimeTypes.AUDIO_AAC, 2).label)
        assertEquals("English · DTS 5.1", audio(MimeTypes.AUDIO_DTS, 6).label)
        assertEquals("English · DTS-HD 7.1", audio(MimeTypes.AUDIO_DTS_HD, 8).label)
        assertEquals("English · FLAC 4 ch", audio(MimeTypes.AUDIO_FLAC, 4).label)
    }

    @Test
    fun `a missing channel count is left out`() {
        assertEquals("English · AAC", audio(MimeTypes.AUDIO_AAC, Format.NO_VALUE).label)
    }

    @Test
    fun `the language is a name, from two or three letter codes`() {
        assertEquals("Japanese · AAC 2.0", audio(MimeTypes.AUDIO_AAC, 2, language = "ja").label)
        assertEquals("French · AAC 2.0", audio(MimeTypes.AUDIO_AAC, 2, language = "fre").label)
    }

    @Test
    fun `an unknown language falls back to the track title, then to Unknown`() {
        assertEquals(
            "Main audio · AAC 2.0",
            audio(MimeTypes.AUDIO_AAC, 2, language = "und", label = "Main audio").label,
        )
        assertEquals("Unknown · AAC 2.0", audio(MimeTypes.AUDIO_AAC, 2, language = null).label)
    }

    @Test
    fun `commentary is detected from the role flag and from the title`() {
        val byRole = audio(MimeTypes.AUDIO_AC3, 2, roleFlags = C.ROLE_FLAG_COMMENTARY)
        assertTrue(byRole.isCommentary)
        assertEquals("English · Dolby Digital 2.0 · Commentary", byRole.label)
        assertTrue(audio(MimeTypes.AUDIO_AC3, 2, label = "Director's Commentary").isCommentary)
        assertFalse(audio(MimeTypes.AUDIO_AC3, 2, label = "Surround").isCommentary)
    }

    @Test
    fun `the selected flag and id are carried over`() {
        val option = audio(MimeTypes.AUDIO_AAC, 2, selected = true)
        assertTrue(option.isSelected)
        assertEquals(id, option.id)
        assertEquals("eng", option.languageCode)
    }

    @Test
    fun `commentary tracks go last and the rest keep their order`() {
        val main = audio(MimeTypes.AUDIO_AC3, 6)
        val commentary = audio(MimeTypes.AUDIO_AC3, 2, roleFlags = C.ROLE_FLAG_COMMENTARY)
        val dub = audio(MimeTypes.AUDIO_AC3, 6, language = "fra")
        val sorted = TrackLabeler.commentaryLast(listOf(commentary, main, dub))
        assertEquals(listOf(main, dub, commentary), sorted)
    }

    @Test
    fun `subtitle labels say language, forced and format`() {
        assertEquals("English · SRT", subtitle(MimeTypes.APPLICATION_SUBRIP).label)
        assertEquals("English · WebVTT", subtitle(MimeTypes.TEXT_VTT).label)
        assertEquals("English · TTML", subtitle(MimeTypes.APPLICATION_TTML).label)
        assertEquals("English · ASS", subtitle(MimeTypes.TEXT_SSA).label)
        assertEquals("English · PGS", subtitle(MimeTypes.APPLICATION_PGS).label)
        assertEquals("English · VobSub", subtitle(MimeTypes.APPLICATION_VOBSUB).label)
        assertEquals("English · DVB", subtitle(MimeTypes.APPLICATION_DVBSUBS).label)
    }

    @Test
    fun `text parsed during extraction is labelled by its original format`() {
        val option = subtitle(MimeTypes.APPLICATION_MEDIA3_CUES, codecs = MimeTypes.APPLICATION_SUBRIP)
        assertEquals("English · SRT", option.label)
    }

    @Test
    fun `forced subtitles are flagged by the selection flag and by the title`() {
        val byFlag = subtitle(MimeTypes.APPLICATION_PGS, selectionFlags = C.SELECTION_FLAG_FORCED)
        assertTrue(byFlag.isForced)
        assertEquals("English · Forced · PGS", byFlag.label)
        assertTrue(subtitle(MimeTypes.APPLICATION_SUBRIP, label = "English [Forced]").isForced)
        assertFalse(subtitle(MimeTypes.APPLICATION_SUBRIP).isForced)
    }

    @Test
    fun `SDH is detected from the role flag and from the title`() {
        val byRole = subtitle(MimeTypes.APPLICATION_SUBRIP, roleFlags = C.ROLE_FLAG_DESCRIBES_MUSIC_AND_SOUND)
        assertTrue(byRole.isSdh)
        assertEquals("English · SDH · SRT", byRole.label)
        assertTrue(subtitle(MimeTypes.APPLICATION_SUBRIP, label = "English SDH").isSdh)
        assertTrue(subtitle(MimeTypes.APPLICATION_SUBRIP, label = "English (hearing impaired)").isSdh)
        assertFalse(subtitle(MimeTypes.APPLICATION_SUBRIP, label = "English").isSdh)
    }

    @Test
    fun `CEA closed captions are CC`() {
        val option = subtitle(MimeTypes.APPLICATION_CEA608)
        assertTrue(option.isSdh)
        assertEquals("English · CC · CEA-608", option.label)
        assertEquals("English · CC · CEA-708", subtitle(MimeTypes.APPLICATION_CEA708).label)
    }

    @Test
    fun `a subtitle without language or title is Unknown`() {
        assertEquals("Unknown · SRT", subtitle(MimeTypes.APPLICATION_SUBRIP, language = null).label)
    }

    @Test
    fun `an unrecognised subtitle format is left out of the label`() {
        assertEquals("English", subtitle("application/x-something").label)
    }

    @Test
    fun `a short list names an audio track by its language and one badge`() {
        val atmos = audio(MimeTypes.AUDIO_E_AC3_JOC, 6)
        assertEquals("English", atmos.name)
        assertEquals("Atmos", atmos.badge)
        assertEquals("5.1", audio(MimeTypes.AUDIO_AC3, 6).badge)
        assertEquals("7.1", audio(MimeTypes.AUDIO_TRUEHD, 8).badge)
        assertEquals("Stereo", audio(MimeTypes.AUDIO_AAC, 2).badge)
        assertEquals("Mono", audio(MimeTypes.AUDIO_AAC, 1).badge)
    }

    @Test
    fun `commentary says so before anything else about its sound`() {
        val option = audio(MimeTypes.AUDIO_AC3, 2, roleFlags = C.ROLE_FLAG_COMMENTARY)
        assertEquals("English", option.name)
        assertEquals("Commentary", option.badge)
    }

    @Test
    fun `an audio track with an odd layout keeps its channel count as its badge`() {
        assertEquals("3 ch", audio(MimeTypes.AUDIO_AAC, 3).badge)
    }

    @Test
    fun `a short list names a subtitle by its language and what kind it is`() {
        val plain = subtitle(MimeTypes.APPLICATION_SUBRIP)
        assertEquals("English", plain.name)
        assertEquals(null, plain.badge)
        assertEquals("SDH", subtitle(MimeTypes.APPLICATION_SUBRIP, label = "English SDH").badge)
        assertEquals("CC", subtitle(MimeTypes.APPLICATION_CEA608).badge)
        assertEquals("Forced", subtitle(MimeTypes.APPLICATION_SUBRIP, selectionFlags = C.SELECTION_FLAG_FORCED).badge)
    }
}
