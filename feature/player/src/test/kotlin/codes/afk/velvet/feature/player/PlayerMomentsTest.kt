package codes.afk.velvet.feature.player

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The moments around starting, failing and ending a video. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerMomentsTest : MomentsTestBase() {
    // --- starting and buffering -----------------------------------------------------------------------------------

    @Test
    fun `starting says what is coming and from where, with the buffer's fill, until the first frame`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            controller.report(PlaybackStatus.Buffering(62))

            val state = expectMostRecentItem()
            assertEquals(PlaybackUi.Starting(62), state.playback)
            assertEquals(listOf("4K", "Dolby Vision", "Atmos"), state.starting?.release?.badges)
            assertEquals("RealDebrid", state.starting?.release?.source)
            assertFalse(state.toString().contains("secret"))

            playing()
            assertNull(expectMostRecentItem().starting)
        }
    }

    @Test
    fun `the start screen knows the episode, the logo and the backdrop once the add-on says`() = runPlayerTest {
        val episode = Video("tt5:2:3", "Who Is Alive?", 2, 3, null, null, null)
        val detail =
            metaDetail("tt5", "Severance", ContentType.Series)
                .copy(logo = "https://img/logo.png", background = "https://img/bg.jpg", videos = listOf(episode))
        meta.respond(ContentType.Series, "tt5", Outcome.Success(detail))
        chooseWithOrigin("tt5:2:3")

        viewModel(PlayerRequest(ContentType.Series, "tt5:2:3", "Severance")).state.observe {
            val starting = expectMostRecentItem().starting
            assertEquals("S2, E3 · Who Is Alive?", starting?.what)
            assertEquals("https://img/logo.png", starting?.logo)
            assertEquals("https://img/bg.jpg", starting?.backdrop)
        }
    }

    @Test
    fun `buffering after the film has played is a stall, not a start`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            playing()
            expectMostRecentItem()

            controller.report(PlaybackStatus.Buffering(43))

            val state = expectMostRecentItem()
            assertEquals(PlaybackUi.Buffering(43), state.playback)
            assertNull(state.starting)
        }
    }

    // --- a release fails ------------------------------------------------------------------------------------------

    @Test
    fun `a dead link is explained and the next best release is chosen, keeping the position`() = runPlayerTest {
        val next = "https://cdn.example.net/secret/dune.1080p.mkv"
        streams.respond(
            "tt1",
            streamResults(
                streamsAddon,
                stream("Dune 2160p", url = dune4k),
                stream("Dune 1080p DDP5.1", url = next, filename = "Dune.2021.1080p.mkv", videoSize = 14_200_000_000),
            ),
        )
        chooseWithOrigin()
        viewModel().state.observe {
            playing(positionMs = 18 * 60_000L)
            controller.report(PlaybackStatus.Error(PlaybackError.SourceUnavailable(403)))

            val failure = expectMostRecentItem().failure
            assertEquals(FailureKind.LinkExpired, failure?.kind)
            assertEquals("RealDebrid says the link has expired. The next best release is ready.", failure?.message)
            assertEquals("18:00", failure?.resumeAt)
            assertEquals("Dune.2021.1080p.mkv", failure?.next?.fileName)
            assertEquals("14.2", failure?.next?.size?.value)
            assertEquals(listOf("1080p", "5.1"), failure?.next?.release?.badges)
            assertFalse(failure.toString().contains("secret"))
        }
    }

    @Test
    fun `playing the next best release continues from where the first one stopped`() = runPlayerTest {
        val next = "https://cdn.example.net/secret/dune.1080p.mkv"
        streams.respond(
            "tt1",
            streamResults(streamsAddon, stream("Dune 2160p", url = dune4k), stream("1080p", url = next)),
        )
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing(positionMs = 18 * 60_000L)
            controller.report(PlaybackStatus.Error(PlaybackError.SourceUnavailable(403)))
            expectMostRecentItem()

            model.moments.onPlayAlternative()

            assertEquals(2, controller.prepared.size)
            assertEquals(18 * 60_000L, controller.prepared.last().startPositionMs)
            assertEquals("play", controller.commands.last())
            assertNull(expectMostRecentItem().failure)
        }
    }

    @Test
    fun `with nothing else on offer the failure says so and offers no release`() = runPlayerTest {
        streams.respond("tt1", streamResults(streamsAddon, stream("Dune 2160p", url = dune4k)))
        chooseWithOrigin()
        viewModel().state.observe {
            playing()
            controller.report(PlaybackStatus.Error(PlaybackError.SourceUnavailable(404)))

            val failure = expectMostRecentItem().failure
            assertEquals("RealDebrid no longer has this file.", failure?.message)
            assertNull(failure?.next)
            assertFalse(failure!!.searching)
        }
    }

    @Test
    fun `a dropped connection is not answered with another release`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            playing()
            controller.report(PlaybackStatus.Error(PlaybackError.Network))

            assertEquals(FailureKind.Network, expectMostRecentItem().failure?.kind)
        }
        assertTrue(streams.requests.isEmpty())
    }

    // --- up next, auto-next and still watching --------------------------------------------------------------------

    private val episodes = (1..6).map { Video("tt5:1:$it", "Episode $it", 1, it, null, "https://img/$it.jpg", null) }

    private fun series(group: String? = "binge") {
        val detail = metaDetail("tt5", "Severance", ContentType.Series).copy(runtime = "49 min", videos = episodes)
        meta.respond(ContentType.Series, "tt5", Outcome.Success(detail))
        episodes.drop(1).forEach { next ->
            streams.respond(
                next.id,
                streamResults(
                    streamsAddon,
                    stream("other", url = "https://cdn.example.net/x/${next.id}-other.mkv", bingeGroup = "other"),
                    stream("same", url = "https://cdn.example.net/x/${next.id}.mkv", bingeGroup = group),
                ),
            )
        }
        chooseWithOrigin("tt5:1:1", bingeGroup = group)
    }

    private fun seriesModel() = viewModel(PlayerRequest(ContentType.Series, "tt5:1:1", "Severance"))

    /** The film is in its credits (the last 40 s of 100 s) and playing. */
    private fun inTheCredits() {
        controller.report(PlayerState(PlaybackStatus.Playing, 100_000))
        controller.report(PlaybackProgress(65_000, 70_000, 100_000))
    }

    @Test
    fun `in the credits the next episode is offered in the same release and counts down from ten`() = runPlayerTest {
        series()
        seriesModel().state.observe {
            inTheCredits()
            testScheduler.advanceTimeBy(1_001)

            val card = expectMostRecentItem().upNext
            assertEquals("E2", card?.code)
            assertEquals("Episode 2", card?.title)
            assertEquals("49 min", card?.runtime)
            assertEquals(true, card?.sameRelease)
            assertEquals(10, card?.secondsLeft)

            testScheduler.advanceTimeBy(3_000)
            assertEquals(7, expectMostRecentItem().upNext?.secondsLeft)
        }
    }

    @Test
    fun `when the countdown ends the next episode plays in the same release from its start`() = runPlayerTest {
        series()
        seriesModel().state.observe {
            inTheCredits()
            testScheduler.advanceTimeBy(12_000)

            assertEquals(2, controller.prepared.size)
            assertEquals(0L, controller.prepared.last().startPositionMs)
            assertTrue(holder.get("tt5:1:2")?.stream?.hints?.bingeGroup == "binge")
            assertNull(expectMostRecentItem().upNext)
        }
    }

    @Test
    fun `watch credits cancels the countdown`() = runPlayerTest {
        series()
        val model = seriesModel()
        model.state.observe {
            inTheCredits()
            testScheduler.advanceTimeBy(3_000)
            assertNotNull(expectMostRecentItem().upNext)

            model.moments.onWatchCredits()
            testScheduler.advanceTimeBy(30_000)

            assertNull(expectMostRecentItem().upNext)
            assertEquals(1, controller.prepared.size)
        }
    }

    @Test
    fun `the card's Play does not wait for the countdown`() = runPlayerTest {
        series()
        val model = seriesModel()
        model.state.observe {
            inTheCredits()
            testScheduler.advanceTimeBy(2_000)

            model.moments.onPlayNext()

            assertEquals(2, controller.prepared.size)
        }
    }

    @Test
    fun `a film and the last episode offer nothing`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            inTheCredits()
            testScheduler.advanceTimeBy(30_000)

            assertNull(expectMostRecentItem().upNext)
            assertEquals(1, controller.prepared.size)
        }
    }

    @Test
    fun `the end of the episode sleep timer stops the next episode from starting`() = runPlayerTest {
        series()
        val model = seriesModel()
        model.state.observe {
            model.tuning.onSetSleep(SleepChoice.EndOfEpisode)
            inTheCredits()
            testScheduler.advanceTimeBy(30_000)

            assertNull(expectMostRecentItem().upNext)
            assertEquals(1, controller.prepared.size)
        }
    }

    /** Lets the credits of the episode that plays now run out, so the next one starts by itself. */
    private fun TestScope.autoNext() {
        inTheCredits()
        testScheduler.advanceTimeBy(12_000)
    }

    @Test
    fun `after three episodes with no touch the player pauses before the next and asks`() = runPlayerTest {
        series()
        seriesModel().state.observe {
            repeat(3) { autoNext() }
            assertEquals(4, controller.prepared.size)

            autoNext()

            val state = expectMostRecentItem()
            assertEquals(StillWatchingUi("Severance", "Episode 5", 3), state.stillWatching)
            assertEquals(4, controller.prepared.size)
            assertEquals("pause", controller.commands.last())
        }
    }

    @Test
    fun `keep watching plays the next episode and starts the count over`() = runPlayerTest {
        series()
        val model = seriesModel()
        model.state.observe {
            repeat(4) { autoNext() }

            model.moments.onKeepWatching()

            assertEquals(5, controller.prepared.size)
            assertNull(expectMostRecentItem().stillWatching)
        }
    }

    @Test
    fun `a touch in between starts the count of episodes played by themselves over`() = runPlayerTest {
        series()
        val model = seriesModel()
        model.state.observe {
            repeat(2) { autoNext() }
            model.controls.touch()
            repeat(2) { autoNext() }

            assertNull(expectMostRecentItem().stillWatching)
            assertEquals(5, controller.prepared.size)
        }
    }

    // --- episodes in the player -----------------------------------------------------------------------------------

    @Test
    fun `the episodes panel lists the season with what is watched, in progress and playing`() = runPlayerTest {
        series()
        progress.record(
            "tt5:1:2",
            watchedTitle("tt5", ContentType.Series),
            position = 10.minutes,
            duration = 49.minutes,
        )
        val model = seriesModel()
        model.state.observe {
            model.controls.onOpenPanel(PlayerPanel.Episodes)

            val list = expectMostRecentItem().episodes
            assertEquals(1, list?.season)
            assertEquals(6, list?.rows?.size)
            assertEquals(EpisodeState.Playing, list?.rows?.first()?.state)
            assertEquals(EpisodeState.InProgress, list?.rows?.get(1)?.state)
            assertEquals(EpisodeState.Unwatched, list?.rows?.get(2)?.state)
        }
    }

    @Test
    fun `choosing an episode plays it in the best release and closes the panel`() = runPlayerTest {
        series()
        val model = seriesModel()
        model.state.observe {
            playing()
            model.controls.onOpenPanel(PlayerPanel.Episodes)

            model.moments.onPlayEpisode("tt5:1:4")

            assertEquals(2, controller.prepared.size)
            assertEquals("tt5:1:4", holder.get("tt5:1:4")?.videoId)
            assertEquals(PlayerPanel.None, expectMostRecentItem().panel)
        }
    }
}
