package codes.afk.velvet.feature.player

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.StartMarks
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.StartLead
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.playback.WarmDepth
import codes.afk.velvet.core.testing.WarmAsked
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.testing.subtitle
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Starts that don't wait: the player prepares as soon as it has the subtitles (from memory when they were asked for
 * ahead), never waiting on what the video is; each start tells the engine what it took before prepare; and the next
 * episode's start is got ready at the preload point, so the up-next and the controls' Next start from storage.
 */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerInstantStartTest : MomentsTestBase() {
    private val episodes = (1..3).map { Video("tt5:1:$it", "Episode $it", 1, it, null, null, null) }
    private val nextLink = "https://cdn.example.net/x/tt5-1-2.mkv"

    private fun series(next: String = "same") {
        val detail = metaDetail("tt5", "Severance", ContentType.Series).copy(videos = episodes)
        meta.respond(ContentType.Series, "tt5", Outcome.Success(detail))
        streams.respond(
            "tt5:1:2",
            streamResults(streamsAddon, stream(next, url = nextLink, bingeGroup = "binge", filename = "S01E02.mkv")),
        )
        chooseWithOrigin("tt5:1:1", bingeGroup = "binge")
    }

    private fun seriesModel() = viewModel(PlayerRequest(ContentType.Series, "tt5:1:1", "Severance"))

    /** The episode plays, 100 s long: its credits are its last 40 s, so the preload point is already behind it. */
    private fun episodePlays() {
        controller.report(PlayerState(PlaybackStatus.Playing, 100_000))
        controller.report(PlaybackProgress(10_000, 20_000, 100_000))
    }

    @Test
    fun `at the preload point the next episode's start is got ready beside the one playing, from its beginning`() =
        runPlayerTest {
            series()
            seriesModel().state.observe {
                episodePlays()

                val asked = warmer.asked.single()
                assertEquals(nextLink, asked.request.url)
                assertEquals(0L, asked.request.startPositionMs)
                assertEquals(WarmDepth.Start, asked.depth)
                assertTrue(asked.besidePlayer)
                assertTrue("its subtitles are asked for too", "tt5:1:2" in subtitles.requests)
            }
        }

    @Test
    fun `on a metered network the next episode gets its link, header and index ready, no media`() = runPlayerTest {
        network.metered.value = true
        series()
        seriesModel().state.observe {
            episodePlays()

            assertEquals(listOf(WarmDepth.Index), warmer.asked.map(WarmAsked::depth))
        }
    }

    @Test
    fun `a next episode a debrid service must download first is never opened ahead`() = runPlayerTest {
        series(next = "[TB download] same")
        seriesModel().state.observe {
            episodePlays()

            assertEquals(emptyList<WarmAsked>(), warmer.asked)
            assertTrue("subtitles open no torrent: they are asked for", "tt5:1:2" in subtitles.requests)
        }
    }

    @Test
    fun `the controls' Next plays the release found for that episode, without asking the add-ons again`() =
        runPlayerTest {
            series()
            val model = seriesModel()
            model.state.observe {
                episodePlays()
                val asked = streams.requests.count { it.second == "tt5:1:2" }

                model.moments.onPlayEpisode("tt5:1:2")

                assertEquals(nextLink, controller.prepared.last().url)
                assertEquals(asked, streams.requests.count { it.second == "tt5:1:2" })
            }
        }

    @Test
    fun `the up-next starts the release it got ready`() = runPlayerTest {
        series()
        seriesModel().state.observe {
            episodePlays()
            controller.report(PlaybackProgress(65_000, 70_000, 100_000))
            testScheduler.advanceTimeBy(12_000)

            assertEquals(warmer.asked.single().request.release, controller.prepared.last().release)
            assertEquals(0L, controller.prepared.last().lead?.choosingMs)
        }
    }

    @Test
    fun `the start tells the engine what it took before prepare, from the viewer's tap`() = runPlayerTest {
        val tapped = time.markNow()
        time += 200.milliseconds
        val chosen = time.markNow()
        holder.set(choice(StartMarks(tapped, chosen)))
        time += 300.milliseconds

        viewModel().state.observe {
            assertEquals(
                StartLead(choosingMs = 200, openingMs = 300, preparingMs = 0),
                controller.prepared.single().lead,
            )
        }
    }

    @Test
    fun `the player prepares without waiting for what the video is`() = runPlayerTest {
        // The add-ons are still asked for the title's meta: the start used to wait up to 2 s for it.
        meta.respond(ContentType.Movie, "tt1", flow { awaitCancellation() })
        choose()

        viewModel().state.observe {
            assertEquals(1, controller.prepared.size)
            assertEquals(listOf("prepare", "play"), controller.commands)
        }
    }

    @Test
    fun `subtitles asked for ahead are what the player prepares with`() = runPlayerTest {
        subtitles.outcome = Outcome.Success(mapOf("eng" to listOf(subtitle("eng"))))
        choose()

        viewModel().state.observe {
            assertEquals(listOf(subtitle("eng").url), controller.prepared.single().subtitles.map { it.url })
        }
    }

    private fun choice(marks: StartMarks) =
        ChosenStream(
            videoId = "tt1",
            title = "Dune",
            stream = stream("4K", url = dune4k),
            subtitles = emptyList(),
            preferredAudioLanguages = listOf("eng"),
            preferredSubtitleLanguages = listOf("eng"),
            marks = marks,
        )
}
