package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.playback.AudioTrackOption
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.SubtitleTrackOption
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.ui.sources.PLAYING_KEY
import codes.afk.velvet.core.ui.sources.SourceStatus
import codes.afk.velvet.core.ui.sources.SourcesContent
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A release chosen in the Sources panel: it plays at the same second, as the film was. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher, the test scheduler
internal class PlayerSourcesSwitchTest : PlaceholderTestBase() {
    private val at = 10.minutes.inWholeMilliseconds

    /** Opens the panel and taps the row of the release named [letter]. */
    private fun PlayerViewModel.pick(letter: String) {
        controls.onOpenPanel(PlayerPanel.Sources)
        val found = state.value.sources?.content as SourcesContent.Found
        transport.onSourcesTouched()
        transport.onChooseSource(found.rows.first { it.name.orEmpty().endsWith(".$letter") }.key)
    }

    private fun tracks(status: PlaybackStatus, audio: Int, subtitle: Int?) =
        PlayerState(
            status,
            2.hours.inWholeMilliseconds,
            listOf("English" to "eng", "French" to "fra").mapIndexed { index, (name, code) ->
                AudioTrackOption(TrackId(1, index), name, code, false, false, isSelected = index == audio)
            },
            listOf("English" to "eng", "French" to "fra").mapIndexed { index, (name, code) ->
                SubtitleTrackOption(TrackId(2, index), name, code, false, false, isSelected = index == subtitle)
            },
        )

    @Test
    fun `it plays at the same second, the panel goes, and playing goes on`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        controller.commands.clear()

        model.pick("B")

        assertEquals(listOf("A", "B"), opened)
        assertEquals(at, controller.prepared.last().startPositionMs)
        // The engine keeps the speed, and whether it plays: nothing is asked of it but to open the other file.
        assertEquals(listOf("prepare"), controller.commands)
        assertEquals(PlayerPanel.None, model.state.value.panel)
        assertEquals("B", model.state.value.about?.fileName?.substringAfterLast('.'))
        assertTrue(checkNotNull(holder.get("tt1")).byHand)
    }

    @Test
    fun `chosen while paused, it stays paused, and at the speed it was`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        model.tuning.onSetSpeed(1.5f)
        controller.report(controller.state.value.copy(status = PlaybackStatus.Paused))
        val adjusted = controller.adjusted.size
        controller.commands.clear()

        model.pick("B")

        assertEquals(listOf("prepare"), controller.commands)
        assertEquals(adjusted, controller.adjusted.size)
        assertEquals(1.5f, model.state.value.tuning.speed, 0f)
    }

    @Test
    fun `the audio and the subtitles the viewer has are chosen again`() = runPlayerTest {
        film(first, second)
        val model = player()
        controller.report(tracks(PlaybackStatus.Playing, audio = 1, subtitle = 1))
        controller.commands.clear()

        model.pick("B")
        controller.report(tracks(PlaybackStatus.Playing, audio = 0, subtitle = 0))

        assertEquals(listOf("prepare", "selectAudioTrack(1, 1)", "selectSubtitleTrack(2, 1)"), controller.commands)
    }

    @Test
    fun `two releases chosen one after the other keep them too`() = runPlayerTest {
        film(first, second, third)
        val model = player()
        controller.report(tracks(PlaybackStatus.Playing, audio = 1, subtitle = null))
        model.pick("B")
        // B never gets as far as having its tracks.
        controller.report(PlayerState(PlaybackStatus.Buffering(0)))

        model.pick("C")
        controller.report(tracks(PlaybackStatus.Playing, audio = 0, subtitle = null))

        assertEquals(listOf("A", "B", "C"), opened)
        assertEquals("selectAudioTrack(1, 1)", controller.commands.last())
    }

    @Test
    fun `the one playing only closes the panel`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        model.controls.onOpenPanel(PlayerPanel.Sources)

        model.transport.onChooseSource(PLAYING_KEY)

        assertEquals(listOf("A"), opened)
        assertEquals(PlayerPanel.None, model.state.value.panel)
    }

    @Test
    fun `a Resume plays the one chosen again, once it plays, and nothing is saved of it before`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()

        model.pick("B")
        assertEquals(kept(first), remembered())
        assertEquals(at, saved()?.position?.inWholeMilliseconds)
        controller.positionMs = at + 1
        model.onLeave {}
        assertEquals(at, saved()?.position?.inWholeMilliseconds)

        filmPlays(at = 12.minutes)
        testScheduler.advanceTimeBy(10_001)

        assertEquals(kept(second), remembered())
        assertEquals(12.minutes, saved()?.position)
    }

    private fun kept(stream: Stream) = playedReleaseOf(releaseOf(torrentio, 0, stream, null, 2.hours))

    @Test
    fun `one not cached says so, and is opened when chosen, which starts its download`() = runPlayerTest {
        val slow = release("D", sign = "[RD download]")
        film(first, slow)
        val model = player()
        filmPlays()
        model.controls.onOpenPanel(PlayerPanel.Sources)
        val row = (model.state.value.sources?.content as SourcesContent.Found).rows.last()
        assertEquals(SourceStatus.NotCached, row.status)

        model.transport.onChooseSource(row.key)

        assertEquals(listOf("A", "D"), opened)
    }

    @Test
    fun `when the one chosen is only a clip the player goes on to another at the same second`() = runPlayerTest {
        film(first, second, third)
        val model = player()
        filmPlays()

        model.pick("C")
        opensClip()

        assertEquals(listOf("A", "C", "A"), opened)
        assertEquals(at, controller.prepared.last().startPositionMs)
        filmPlays()
        assertEquals(PlaceholderNoteUi(episode = false), model.state.value.placeholderNote)
    }

    @Test
    fun `a clip seen before plays when it is chosen, and nothing of it is kept`() = runPlayerTest {
        film(first, second)
        val model = player()
        opensClip()
        filmPlays()
        testScheduler.advanceTimeBy(10_001)
        val before = remembered()

        model.pick("A")
        clipPlays(atMs = 12_000)
        testScheduler.advanceTimeBy(20_001)

        assertEquals(listOf("A", "B", "A"), opened)
        assertEquals(before, remembered())
        assertEquals(10.minutes, saved()?.position)
    }

    @Test
    fun `chosen while a clip plays, the release starts where the film was wanted, not at the clip's second`() =
        runPlayerTest {
            film(first, second)
            val model = player()
            opensClip()
            filmPlays()
            model.pick("A")
            clipPlays(atMs = 12_000)

            model.pick("B")

            assertEquals("B", opened.last())
            assertEquals(at, controller.prepared.last().startPositionMs)
        }

    @Test
    fun `when the one chosen fails, the failure card says so`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        model.pick("B")

        controller.report(PlaybackStatus.Error(PlaybackError.CorruptMedia))

        assertEquals(PlaybackUi.Failed(FailureKind.CorruptMedia), model.state.value.playback)
        assertNotNull(model.state.value.failure)
    }

    @Test
    fun `chosen from the failure card, it goes on from where the failed one stopped and the card goes`() =
        runPlayerTest {
            film(first, second, third)
            val model = player()
            filmPlays()
            // Refused, refused when tried again, and refused from its fresh link.
            repeat(3) { controller.report(PlaybackStatus.Error(PlaybackError.SourceUnavailable(403))) }
            assertTrue(model.state.value.playback is PlaybackUi.Failed)

            model.pick("C")

            assertEquals("C", opened.last())
            assertEquals(at, controller.prepared.last().startPositionMs)
            assertNull(model.state.value.failure)
            assertTrue(model.state.value.playback is PlaybackUi.Buffering)
            assertEquals(PlayerPanel.None, model.state.value.panel)
        }

    @Test
    fun `chosen when there were only clips, it starts where the film was wanted`() = runPlayerTest {
        film(first)
        savedAt(40.minutes)
        preferences.updatePlayback { it.copy(askBeforeResuming = false) }
        val model = player()
        opensClip()
        assertEquals(PlaybackUi.Failed(FailureKind.OnlyPlaceholders), model.state.value.playback)
        streams.respond("tt1", streamResults(torrentio, first, second))

        model.pick("B")

        assertEquals("B", opened.last())
        assertEquals(40.minutes.inWholeMilliseconds, controller.prepared.last().startPositionMs)
        assertTrue(controller.commands.last() == "play")
    }

    @Test
    fun `a release with no sound here says so again when the next one has none either`() = runPlayerTest {
        film(first, second)
        val model = player()
        controller.report(PlayerState(PlaybackStatus.Playing, unplayableAudio = listOf("DTS:X")))
        model.moments.onKeepWatchingSilent()
        assertNull(model.state.value.soundNotice)

        model.pick("B")
        controller.report(PlayerState(PlaybackStatus.Playing, unplayableAudio = listOf("DTS")))

        assertNotNull(model.state.value.soundNotice)
    }
}
