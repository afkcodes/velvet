package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.Viewing
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Transport
import codes.afk.velvet.core.testing.FakeConnectionSpeedRepository
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.metaDetail
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** What ranking weighs besides the releases: the viewer's choices, the connection and the video's runtime. */
class ViewingLoaderTest {
    private val preferences = FakePreferencesRepository()
    private val speeds = FakeConnectionSpeedRepository()
    private val meta = FakeMetaRepository()
    private val choices = FakePlayerChoicesRepository()
    private val viewings = ViewingLoader(preferences, speeds, meta, choices)

    @Test
    fun `a movie's viewing has the viewer's choices, the usual speed and the movie's runtime`() = runTest {
        meta.respond(
            ContentType.Movie,
            "tt37287335",
            Outcome.Success(metaDetail("tt37287335").copy(runtime = "109 min")),
        )
        preferences.update {
            it.copy(playback = PlaybackPreferences(quality = PreferredQuality.Uhd, audioLanguage = "it"))
        }
        speeds.speed.value = ConnectionSpeed(Transport.Wifi, 25_000_000)

        assertEquals(
            Viewing(PreferredQuality.Uhd, listOf("ita", "it"), 25_000_000, 109.minutes),
            viewings.viewing(ContentType.Movie, "tt37287335").first(),
        )
    }

    @Test
    fun `an episode runs as long as its series says its episodes do`() = runTest {
        val series = metaDetail("tt0903747", type = ContentType.Series).copy(runtime = "49 min")
        meta.respond(ContentType.Series, "tt0903747", Outcome.Success(series))

        assertEquals(49.minutes, viewings.viewing(ContentType.Series, "tt0903747:1:1").first().runtime)
    }

    @Test
    fun `a show whose audio was picked by hand is ranked in that language alone, every episode of it`() = runTest {
        preferences.update { it.copy(playback = PlaybackPreferences(audioLanguage = "en")) }
        choices.setAudioLanguage("tt0903747", "hin")

        val show = viewings.viewing(ContentType.Series, "tt0903747:2:5").first()
        assertEquals(listOf("hin", "hi"), show.audioLanguages)
        assertEquals("hin", show.titleLanguage)
        val other = viewings.viewing(ContentType.Series, "tt7366338:1:1").first()
        assertEquals(listOf("eng", "en"), other.audioLanguages)
        assertEquals(null, other.titleLanguage)
    }

    @Test
    fun `a show watched in Settings' own language has no language of its own for Play to lift`() = runTest {
        preferences.update { it.copy(playback = PlaybackPreferences(audioLanguage = "en")) }
        choices.setAudioLanguage("tt0903747", "eng")

        assertEquals(null, viewings.viewing(ContentType.Series, "tt0903747:1:1").first().titleLanguage)
    }

    @Test
    fun `a later pick replaces the language the show is ranked in`() = runTest {
        choices.setAudioLanguage("tt0903747", "hin")
        val viewing = viewings.viewing(ContentType.Series, "tt0903747:1:1")

        choices.setAudioLanguage("tt0903747", "tam")

        assertEquals(listOf("tam", "ta"), viewing.first().audioLanguages)
    }

    @Test
    fun `a title no add-on knows has no runtime, and an unmeasured connection no speed`() = runTest {
        val viewing = viewings.viewing(ContentType.Movie, "tt-unknown").first()

        assertEquals(null, viewing.runtime)
        assertEquals(null, viewing.speedBps)
    }
}
