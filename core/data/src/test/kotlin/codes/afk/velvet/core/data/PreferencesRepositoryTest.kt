package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.testing.FakePreferencesStore
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesRepositoryTest {
    private val store = FakePreferencesStore()
    private val repository = DefaultPreferencesRepository(store)

    @Test
    fun `changing one playback choice leaves the others`() = runBlocking {
        repository.updatePlayback { it.copy(quality = PreferredQuality.Uhd) }
        repository.updatePlayback { it.copy(askBeforeResuming = false) }

        val playback = repository.preferences.first().playback

        assertEquals(PreferredQuality.Uhd, playback.quality)
        assertEquals(false, playback.askBeforeResuming)
        assertEquals(true, playback.matchFrameRate)
    }

    @Test
    fun `changing the accent keeps the paper and the rest of the preferences`() = runBlocking {
        repository.updateAppearance { it.copy(paper = PaperChoice.Charcoal) }
        repository.updateAppearance { it.copy(accent = AccentChoice.Cobalt) }

        val preferences = repository.preferences.first()

        assertEquals(Appearance(PaperChoice.Charcoal, AccentChoice.Cobalt), preferences.appearance)
        assertEquals(PlaybackPreferences(), preferences.playback)
        assertEquals(SubtitleStyle(), preferences.subtitleStyle)
    }

    @Test
    fun `changing one subtitle choice keeps the others and the rest of the preferences`() = runBlocking {
        repository.updateSubtitleStyle { it.copy(size = SubtitleSize.Huge) }
        repository.updateSubtitleStyle { it.copy(edge = SubtitleEdge.Outline) }

        val preferences = repository.preferences.first()

        assertEquals(SubtitleStyle(size = SubtitleSize.Huge, edge = SubtitleEdge.Outline), preferences.subtitleStyle)
        assertEquals(PlaybackPreferences(), preferences.playback)
    }

    @Test
    fun `a subtitle style that cannot be written is a storage error`() = runBlocking {
        store.failWith = IOException("disk full")

        assertEquals(DomainError.Storage, repository.updateSubtitleStyle { SubtitleStyle() }.error())
    }

    @Test
    fun `a write that fails is a storage error`() = runBlocking {
        store.failWith = IOException("disk full")

        assertEquals(DomainError.Storage, repository.updateAppearance { it.copy(accent = AccentChoice.Lime) }.error())
    }

    @Test
    fun `no chosen language means the device's language, in both spellings`() {
        val device = Locale.forLanguageTag("fr-CA")

        assertEquals(listOf("fra", "fr"), PlaybackPreferences().audioLanguageCodes(device))
        assertEquals(listOf("fra", "fr"), PlaybackPreferences().subtitleLanguageCodes(device))
    }

    @Test
    fun `a chosen language beats the device's, for audio and subtitles apart`() {
        val chosen = PlaybackPreferences(audioLanguage = "ja", subtitleLanguage = "en")
        val device = Locale.forLanguageTag("fr")

        assertEquals(listOf("jpn", "ja"), chosen.audioLanguageCodes(device))
        assertEquals(listOf("eng", "en"), chosen.subtitleLanguageCodes(device))
    }

    @Test
    fun `subtitles off prefer no language, so only forced ones can show`() {
        val off = PlaybackPreferences(subtitles = SubtitleMode.Off, subtitleLanguage = "en")

        assertEquals(emptyList<String>(), off.subtitleLanguageCodes(Locale.ENGLISH))
        assertEquals(listOf("eng", "en"), off.audioLanguageCodes(Locale.ENGLISH))
    }
}
