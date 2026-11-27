package codes.afk.velvet.core.playback

import codes.afk.velvet.core.model.PickedSubtitles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TrackDefaultsTest {
    private fun audio(index: Int, language: String?, commentary: Boolean = false) =
        AudioTrackOption(TrackId(index, 0), "audio $index", language, commentary, isAtmos = false, isSelected = false)

    private fun subtitle(
        index: Int,
        language: String?,
        forced: Boolean = false,
        sdh: Boolean = false,
    ) = SubtitleTrackOption(TrackId(index, 0), "sub $index", language, forced, sdh, isSelected = false)

    @Test
    fun `audio follows the order of the preferred languages`() {
        val options = listOf(audio(0, "eng"), audio(1, "jpn"), audio(2, "fra"))
        assertEquals(TrackId(1, 0), TrackDefaults.audio(options, listOf("ja", "en")))
        assertEquals(TrackId(0, 0), TrackDefaults.audio(options, listOf("de", "eng")))
    }

    @Test
    fun `audio matches two letter preferences against three letter tracks`() {
        assertEquals(TrackId(0, 0), TrackDefaults.audio(listOf(audio(0, "fre")), listOf("fr")))
    }

    @Test
    fun `commentary is never the default when a real track in the language exists`() {
        val options = listOf(audio(0, "eng", commentary = true), audio(1, "eng"))
        assertEquals(TrackId(1, 0), TrackDefaults.audio(options, listOf("eng")))
    }

    @Test
    fun `a commentary track alone is not chosen over the engine's own default`() {
        assertNull(TrackDefaults.audio(listOf(audio(0, "eng", commentary = true)), listOf("eng")))
    }

    @Test
    fun `audio keeps the engine default when nothing matches or nothing is preferred`() {
        val options = listOf(audio(0, "eng"), audio(1, null))
        assertNull(TrackDefaults.audio(options, listOf("jpn")))
        assertNull(TrackDefaults.audio(options, emptyList()))
        assertNull(TrackDefaults.audio(emptyList(), listOf("eng")))
    }

    @Test
    fun `subtitles are off when the audio is in a preferred language`() {
        val options = listOf(subtitle(0, "eng"), subtitle(1, "spa"))
        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(options, "eng", listOf("eng")))
        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(options, "en", listOf("eng")))
    }

    @Test
    fun `subtitles turn on in the preferred language when the audio is not`() {
        val options = listOf(subtitle(0, "jpn"), subtitle(1, "eng"))
        assertEquals(SubtitleChoice.Track(TrackId(1, 0)), TrackDefaults.subtitle(options, "jpn", listOf("eng")))
    }

    @Test
    fun `subtitles follow the order of the preferred languages`() {
        val options = listOf(subtitle(0, "spa"), subtitle(1, "eng"))
        val choice = TrackDefaults.subtitle(options, "jpn", listOf("eng", "spa"))
        assertEquals(SubtitleChoice.Track(TrackId(1, 0)), choice)
    }

    @Test
    fun `full subtitles beat SDH and forced ones in the same language`() {
        val options = listOf(subtitle(0, "eng", forced = true), subtitle(1, "eng", sdh = true), subtitle(2, "eng"))
        assertEquals(SubtitleChoice.Track(TrackId(2, 0)), TrackDefaults.subtitle(options, "jpn", listOf("eng")))
    }

    @Test
    fun `SDH is used when there is no plain track, and forced only as the last resort`() {
        val withSdh = listOf(subtitle(0, "eng", forced = true), subtitle(1, "eng", sdh = true))
        assertEquals(SubtitleChoice.Track(TrackId(1, 0)), TrackDefaults.subtitle(withSdh, "jpn", listOf("eng")))
        val onlyForced = listOf(subtitle(0, "eng", forced = true))
        assertEquals(SubtitleChoice.Track(TrackId(0, 0)), TrackDefaults.subtitle(onlyForced, "jpn", listOf("eng")))
    }

    @Test
    fun `a forced track in the audio language is shown automatically`() {
        val options = listOf(subtitle(0, "eng"), subtitle(1, "eng", forced = true))
        assertEquals(SubtitleChoice.Track(TrackId(1, 0)), TrackDefaults.subtitle(options, "eng", listOf("eng")))
        assertEquals(SubtitleChoice.Track(TrackId(1, 0)), TrackDefaults.subtitle(options, "eng", emptyList()))
    }

    @Test
    fun `a forced track in another language is not shown for this audio`() {
        val options = listOf(subtitle(0, "fra", forced = true))
        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(options, "eng", listOf("eng")))
    }

    @Test
    fun `subtitles stay off when no preference is set or nothing matches`() {
        val options = listOf(subtitle(0, "eng"))
        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(options, "jpn", emptyList()))
        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(options, "jpn", listOf("deu")))
        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(emptyList(), "jpn", listOf("eng")))
    }

    @Test
    fun `unknown audio language counts as not preferred`() {
        val options = listOf(subtitle(0, "eng"))
        assertEquals(SubtitleChoice.Track(TrackId(0, 0)), TrackDefaults.subtitle(options, null, listOf("eng")))
    }

    // --- what the viewer picked in the title ------------------------------------------------------------------------

    @Test
    fun `the audio language picked for the title comes ahead of Settings', and Settings' when the release lacks it`() {
        val options = listOf(audio(0, "eng"), audio(1, "hin"))
        // The session puts the title's language first: "hin", then Settings' "eng" and "en".
        assertEquals(TrackId(1, 0), TrackDefaults.audio(options, listOf("hin", "eng", "en")))
        assertEquals(TrackId(0, 0), TrackDefaults.audio(listOf(audio(0, "eng"), audio(1, "jpn")), listOf("hin", "eng")))
    }

    @Test
    fun `a language picked for the title is shown even when the audio is in a preferred language`() {
        val options = listOf(subtitle(0, "eng", sdh = true), subtitle(1, "eng"), subtitle(2, "spa"))
        val picked = PickedSubtitles.InLanguage("eng")

        assertEquals(SubtitleChoice.Track(TrackId(1, 0)), TrackDefaults.subtitle(options, "eng", listOf("eng"), picked))
        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(options, "eng", listOf("eng")))
    }

    @Test
    fun `a language picked for the title wins over Settings' languages, spelt either way`() {
        val options = listOf(subtitle(0, "eng"), subtitle(1, "spa"))

        val choice = TrackDefaults.subtitle(options, "jpn", listOf("eng"), PickedSubtitles.InLanguage("es"))

        assertEquals(SubtitleChoice.Track(TrackId(1, 0)), choice)
    }

    @Test
    fun `a picked language this release lacks leaves the usual rules to decide`() {
        val options = listOf(subtitle(0, "eng"), subtitle(1, "fra"))

        val choice = TrackDefaults.subtitle(options, "jpn", listOf("eng"), PickedSubtitles.InLanguage("hin"))

        assertEquals(SubtitleChoice.Track(TrackId(0, 0)), choice)
    }

    @Test
    fun `subtitles picked off stay off, but for the forced ones that translate the language heard`() {
        val options = listOf(subtitle(0, "eng"), subtitle(1, "jpn", forced = true))

        assertEquals(SubtitleChoice.Off, TrackDefaults.subtitle(options, "fra", listOf("eng"), PickedSubtitles.Off))
        assertEquals(
            SubtitleChoice.Track(TrackId(1, 0)),
            TrackDefaults.subtitle(options, "jpn", listOf("eng"), PickedSubtitles.Off),
        )
    }
}
