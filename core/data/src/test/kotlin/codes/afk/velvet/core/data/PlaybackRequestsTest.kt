package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.model.PickedSubtitles
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.ReleaseIdentity
import codes.afk.velvet.core.model.StartLead
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.subtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The one request the player and the warm-up open a release with. */
class PlaybackRequestsTest {
    private val aio = addon("AIOStreams", isAiostreams = true)

    @Test
    fun `the request carries the link, the release's identity, the subtitles and the start's lead`() {
        val named = stream("4K", url = "https://cdn.example.net/a.mkv", filename = "Dune.mkv", videoSize = 42)
        val choice =
            releaseOf(aio, 0, named, null).toChosen("tt1", "Dune", PlaybackPreferences(subtitleLanguage = "en"))
        val lead = StartLead(choosingMs = 10, openingMs = 20, preparingMs = 30)

        val request = playbackRequestOf(choice, mapOf("en" to listOf(subtitle("en"))), 5_000, lead)

        assertEquals("https://cdn.example.net/a.mkv", request?.url)
        assertEquals(5_000L, request?.startPositionMs)
        assertEquals(ReleaseIdentity(aio.key.value, "Dune.mkv", 42), request?.release)
        assertEquals(1, request?.subtitles?.size)
        assertEquals(lead, request?.lead)
    }

    @Test
    fun `what the viewer picked in the title leads the audio languages and starts the subtitles`() {
        val choice = releaseOf(aio, 0, stream("4K"), null).toChosen("tt1", "Dune", PlaybackPreferences())
        val picked = TitleChoices(audioLanguage = "hin", subtitles = PickedSubtitles.InLanguage("eng"))

        val request = playbackRequestOf(choice, null, 0, picked = picked)

        assertEquals(listOf("hin") + choice.preferredAudioLanguages, request?.preferredAudioLanguages)
        assertEquals(PickedSubtitles.InLanguage("eng"), request?.pickedSubtitles)
        assertEquals(choice.preferredAudioLanguages, playbackRequestOf(choice, null, 0)?.preferredAudioLanguages)
        assertNull(playbackRequestOf(choice, null, 0)?.pickedSubtitles)
    }

    @Test
    fun `a release whose hints name no file is named by what its text says`() {
        val release =
            releaseOf(aio, 0, stream("[TB+] AIOStreams 4K", description = "Dune.2021.2160p.mkv\n💾 2 GB"), null)

        assertEquals(ReleaseIdentity(aio.key.value, release.name, release.sizeBytes), identityOf(release))
    }

    @Test
    fun `a release with no link to open makes no request`() {
        val torrent = stream().copy(source = StreamSource.Torrent("abcdef", 0, emptyList()))
        val choice = releaseOf(aio, 0, torrent, null).toChosen("tt1", "Dune", PlaybackPreferences())

        assertNull(playbackRequestOf(choice, null, 0))
    }
}
