package codes.afk.velvet.feature.player

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.playback.MediaFile
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A release that opens a placeholder clip is left for the next best one by itself, at the place the viewer wanted. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerPlaceholderTest : PlaceholderTestBase() {
    @Test
    fun `a clip is stopped at once and the next best release starts, the start screen up all along`() = runPlayerTest {
        film(first, second)
        val model = player()
        assertNotNull(model.state.value.starting)

        opensClip()

        assertEquals(listOf("A", "B"), opened)
        val stopped = controller.commands.indexOf("discard")
        assertEquals(listOf("prepare", "play"), controller.commands.subList(0, stopped))
        assertTrue(model.state.value.playback is PlaybackUi.Starting)
        assertNotNull(model.state.value.starting)
    }

    @Test
    fun `while the next release is being found the start screen stays up`() = runPlayerTest {
        film(first, second)
        val model = player()
        val slow = streamResults(torrentio, first, second)
        streams.respond(
            "tt1",
            flow {
                delay(3_000)
                emit(slow)
            },
        )

        opensClip()

        assertEquals(listOf("A"), opened)
        assertEquals(PlaybackUi.Starting(0), model.state.value.playback)
        assertNotNull(model.state.value.starting)

        advanceTimeBy(3_001)
        assertEquals(listOf("A", "B"), opened)
    }

    @Test
    fun `a real film, an HLS or live stream, and a file of unknown length are left alone`() = runPlayerTest {
        film(first, second)
        player()

        opens(durationMs = 30_000, file = null)
        opensFilm()
        filmPlays()

        assertEquals(listOf("A"), opened)
        assertFalse(controller.commands.contains("discard"))
    }

    @Test
    fun `a Resume moves on to the next release at the saved place, playing at once`() = runPlayerTest {
        savedAt(1.hours)
        film(first, second)
        val model = player(request.copy(resume = true))

        clipPlays(PlaybackStatus.Ended, atMs = 30_000)

        assertEquals(listOf("A", "B"), opened)
        assertEquals(1.hours.inWholeMilliseconds, controller.prepared.last().startPositionMs)
        assertEquals("play", controller.commands.last())
        assertNull(model.state.value.resume)
    }

    @Test
    fun `a start that asks before resuming asks again for the next release`() = runPlayerTest {
        savedAt(1.hours)
        film(first, second)
        val model = player()
        assertEquals("1:00:00", model.state.value.resume?.position)

        opensClip()

        assertEquals(1.hours.inWholeMilliseconds, controller.prepared.last().startPositionMs)
        assertEquals("1:00:00", model.state.value.resume?.position)
        assertFalse(controller.commands.contains("play"))
    }

    @Test
    fun `an answer already given is not asked for again`() = runPlayerTest {
        savedAt(1.hours)
        film(first, second, third)
        val model = player()

        model.transport.onResume()
        opensClip()
        assertEquals(1.hours.inWholeMilliseconds, controller.prepared.last().startPositionMs)
        assertNull(model.state.value.resume)
        assertEquals("play", controller.commands.last())
    }

    @Test
    fun `Start over is kept for the next release`() = runPlayerTest {
        savedAt(1.hours)
        film(first, second)
        val model = player()

        model.transport.onStartOver()
        opensClip()

        assertEquals(0L, controller.prepared.last().startPositionMs)
        assertNull(model.state.value.resume)
        assertEquals("play", controller.commands.last())
    }

    @Test
    fun `only releases that make no service fetch anything are opened by itself`() = runPlayerTest {
        film(first, release("D", sign = "[RD download]"), release("U", sign = "Unsigned"), second)
        player()

        opensClip()
        opensClip()

        assertEquals(listOf("A", "B"), opened)
    }

    @Test
    fun `at most four are tried by itself, never one twice, and then the card says why`() = runPlayerTest {
        film(*('A'..'H').map { release("$it") }.toTypedArray())
        val model = player()

        repeat(5) { opensClip() }

        assertEquals(listOf("A", "B", "C", "D", "E"), opened)
        val state = model.state.value
        assertEquals(PlaybackUi.Failed(FailureKind.OnlyPlaceholders), state.playback)
        assertTrue(state.controlsVisible)
        assertNull(state.failure)
        assertEquals(
            "The sources Velvet tried only had placeholder clips.",
            failureMessage(FailureKind.OnlyPlaceholders, "RealDebrid", hasNext = false),
        )
    }

    @Test
    fun `with no other release the card speaks, and the clip never plays`() = runPlayerTest {
        film(first)
        val model = player()

        opensClip()

        assertEquals(listOf("A"), opened)
        assertEquals(PlaybackUi.Failed(FailureKind.OnlyPlaceholders), model.state.value.playback)
        assertEquals(PlaybackStatus.Idle, controller.state.value.status)
    }

    @Test
    fun `a short note says so once the next release plays, and goes once seen`() = runPlayerTest {
        film(first, second)
        val model = player()
        opensClip()
        assertNull(model.state.value.placeholderNote)

        filmPlays()
        assertEquals(PlaceholderNoteUi(episode = false), model.state.value.placeholderNote)

        advanceTimeBy(CONTROLS_HIDE_MILLIS + NOTICE_MILLIS + 1)
        assertNull(model.state.value.placeholderNote)
    }

    @Test
    fun `a video that plays the first time says nothing`() = runPlayerTest {
        film(first, second)
        val model = player()

        opensFilm()
        filmPlays()

        assertNull(model.state.value.placeholderNote)
    }

    @Test
    fun `an episode's clip is left for the next release from the beginning, and the note says episode`() =
        runPlayerTest {
            series("A", "B")
            val model = player(seriesRequest())

            opensClip()
            assertEquals(listOf("tt5:1:1-A", "tt5:1:1-B"), opened)
            filmPlays()

            assertEquals(PlaceholderNoteUi(episode = true), model.state.value.placeholderNote)
        }

    @Test
    fun `the next episode's clip is left for its next release from the beginning`() = runPlayerTest {
        series("A", "B")
        player(seriesRequest())
        opens(49.minutes.inWholeMilliseconds, MediaFile(8_000_000_000), PlaybackStatus.Playing)
        filmPlays(at = 1.hours + 59.minutes)
        advanceTimeBy(12_000)
        assertEquals(listOf("tt5:1:1-A", "tt5:1:2-A"), opened)

        opensClip()

        assertEquals("tt5:1:2-B", opened.last())
        assertEquals(0L, controller.prepared.last().startPositionMs)
        assertEquals("tt5:1:2", holder.get("tt5:1:2")?.videoId)
    }

    @Test
    fun `a short special is never taken for a clip`() = runPlayerTest {
        series("A", "B", playing = special)
        player(seriesRequest(special))

        clipPlays()

        assertEquals(listOf("tt5:0:1-A"), opened)
    }

    @Test
    fun `with no meta a film's clip is told by its sizes alone, and an episode's is never`() = runPlayerTest {
        film(first, second)
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1").copy(runtime = null)))
        player()

        opensClip()

        assertEquals(listOf("A", "B"), opened)
    }

    @Test
    fun `choosing a clip by hand leaves it the first time, and plays it the second`() = runPlayerTest {
        savedAt(1.hours)
        film(first, second, byHand = true)
        player()
        opensClip()
        assertEquals(listOf("A", "B"), opened)

        leave()
        holder.set(choice(first, byHand = true))
        player(request.copy(resume = true))
        clipPlays()
        advanceTimeBy(SAVE_EVERY_MILLIS + 1)

        assertEquals(listOf("A", "B", "A"), opened)
        assertEquals(PlaybackStatus.Playing, controller.state.value.status)
        // It is still not the film: nothing of it is kept.
        assertEquals(1.hours, saved()?.position)
        assertNull(remembered())
    }

    @Test
    fun `a clip played by hand offers no next episode at its end`() = runPlayerTest {
        series("A", "B")
        player(seriesRequest())
        opensClip()
        leave()
        holder.set(choice(release("tt5:1:1-A", bingeGroup = "binge-A"), "tt5:1:1", byHand = true))
        val model = player(seriesRequest())

        clipPlays(atMs = 29_000)
        clipPlays(PlaybackStatus.Ended, atMs = 30_000)
        advanceTimeBy(30_000)

        assertNull(model.state.value.upNext)
        assertEquals("tt5:1:1-A", opened.last())
    }

    @Test
    fun `a clip chosen by hand that is the real film by now is saved as any, and no longer passed over`() =
        runPlayerTest {
            film(first, second, byHand = true)
            player()
            opensClip()
            assertEquals(1, placeholders.seen("tt1").releases())

            leave()
            holder.set(choice(first, byHand = true))
            player(request.copy(resume = true))
            filmPlays(at = 20.minutes)
            advanceTimeBy(SAVE_EVERY_MILLIS + 1)

            assertEquals(20.minutes, saved()?.position)
            assertEquals("Dune.2021.1080p.A", remembered()?.name)
            assertEquals(0, placeholders.seen("tt1").releases())
        }

    private fun codes.afk.velvet.core.data.SeenPlaceholders.releases() =
        listOf(first, second).count { choice(it).release!! in this }

    @Test
    fun `Play's own pick of a clip seen before is looked at again, never played as the film`() = runPlayerTest {
        film(first)
        player()
        opensClip()
        leave()

        val model = player()
        opensClip()

        assertEquals(PlaybackUi.Failed(FailureKind.OnlyPlaceholders), model.state.value.playback)
    }

    @Test
    fun `after a failure the next best release is not a clip seen`() = runPlayerTest {
        film(first, second, third)
        val model = player()
        opensClip()
        controller.report(PlaybackStatus.Error(PlaybackError.CorruptMedia))
        model.moments.onPlayAlternative()

        assertEquals(listOf("A", "B", "C"), opened)
    }

    @Test
    fun `a link that is a clip when it is opened again mid-film is left at the second the viewer was at`() =
        runPlayerTest {
            film(first, second)
            val model = player()
            opensFilm()
            filmPlays(at = 50.minutes)

            controller.report(PlaybackStatus.Error(PlaybackError.SourceUnavailable(403)))
            assertEquals(listOf("A", "A"), opened)
            clipPlays(PlaybackStatus.Ended, atMs = 30_000)

            assertEquals(listOf("A", "A", "B"), opened)
            assertEquals(50.minutes.inWholeMilliseconds, controller.prepared.last().startPositionMs)
            assertEquals(50.minutes, saved()?.position ?: 50.minutes)
            assertTrue(model.state.value.playback is PlaybackUi.Starting)
        }

    @Test
    fun `an episode the viewer picks while the next release is being found is what plays`() = runPlayerTest {
        series("A", "B")
        val model = player(seriesRequest())
        streams.respond("tt5:1:1", flow { delay(5_000) })
        opensClip()

        model.moments.onPlayEpisode("tt5:1:3")
        advanceTimeBy(20_000)

        assertEquals(listOf("tt5:1:1-A", "tt5:1:3-A"), opened)
    }

    @Test
    fun `the log says it without a file name, a link or an add-on's address`() = runPlayerTest {
        film(first, second)
        player()

        opensClip()

        val said = logger.lines.filter { "Placeholder" in it }
        assertEquals(
            listOf(
                "D/Placeholder: a file of 30s and 5 MB, stated as 8000 MB, is a placeholder clip, not the video (1)"
            ),
            said,
        )
        assertTrue(logger.lines.none { "example" in it || "Dune" in it || "http" in it })
    }

    @Test
    fun `releases that name no file are still never opened twice`() = runPlayerTest {
        val bare = ('A'..'C').map { stream("$it", url = "https://cdn.example.net/secret/$it.mkv") }
        film(*bare.toTypedArray())
        val model = player()

        repeat(3) { opensClip() }

        assertEquals(opened.distinct(), opened)
        assertEquals(PlaybackUi.Failed(FailureKind.OnlyPlaceholders), model.state.value.playback)
    }
}
