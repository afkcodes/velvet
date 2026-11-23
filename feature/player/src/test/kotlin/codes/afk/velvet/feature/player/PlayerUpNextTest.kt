package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.searchResult
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.testing.watchedTitle
import codes.afk.velvet.core.ui.FileSize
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

/** The moments at the end of an episode: up next, auto-next, still watching, and the episodes panel. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerUpNextTest : MomentsTestBase() {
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
    fun `the next episode is known from the start, for the controls' Next`() = runPlayerTest {
        series()
        seriesModel().state.observe {
            playing(positionMs = 5_000)

            assertEquals("tt5:1:2", expectMostRecentItem().nextEpisode)
        }
    }

    @Test
    fun `a film has no next episode`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            playing(positionMs = 5_000)

            assertNull(expectMostRecentItem().nextEpisode)
        }
    }

    @Test
    fun `about this release names its file, size, service and add-on, never its link`() = runPlayerTest {
        val stream = stream("Dune 2160p", url = dune4k)
        val details =
            searchResult("Dune.Part.Two.2024.2160p.REMUX.DV.mkv")
                .copy(service = "realdebrid", sizeBytes = 78_400_000_000)
        holder.set(
            ChosenStream(
                videoId = "tt1",
                title = "Dune",
                stream = stream,
                subtitles = emptyList(),
                preferredAudioLanguages = listOf("eng"),
                preferredSubtitleLanguages = listOf("eng"),
                release = releaseOf(streamsAddon, 0, stream, details),
            )
        )
        viewModel().state.observe {
            val about = expectMostRecentItem().about

            assertEquals("the file name, as the release names it", "Dune.Part.Two.2024.2160p.REMUX.DV", about?.fileName)
            assertEquals(FileSize("78.4", "GB"), about?.size)
            assertEquals("RealDebrid", about?.service)
            assertEquals("AIOStreams", about?.addon)
            assertFalse(about.toString().contains("secret"))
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
