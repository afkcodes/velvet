package codes.afk.velvet.feature.player

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.EpisodeInfo
import codes.afk.velvet.core.data.VideoInfo
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.streamResults
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The moments around starting a video and a release that fails. */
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
    fun `the title's picture stays once the film plays, for TV focus to take the title's colour from`() =
        runPlayerTest {
            val episode = Video("tt5:2:3", "Who Is Alive?", 2, 3, null, null, null)
            val detail =
                metaDetail("tt5", "Severance", ContentType.Series)
                    .copy(background = "https://img/bg.jpg", videos = listOf(episode))
            meta.respond(ContentType.Series, "tt5", Outcome.Success(detail))
            chooseWithOrigin("tt5:2:3")

            viewModel(PlayerRequest(ContentType.Series, "tt5:2:3", "Severance")).state.observe {
                assertEquals("https://img/bg.jpg", expectMostRecentItem().art)
                playing()
                val state = expectMostRecentItem()
                assertNull(state.starting)
                assertEquals("https://img/bg.jpg", state.art)
            }
        }

    @Test
    fun `the top row names the episode over its series and number, and a film by its name`() = runPlayerTest {
        val episode = Video("tt5:2:3", "Who Is Alive?", 2, 3, null, null, null)
        val detail = metaDetail("tt5", "Severance", ContentType.Series).copy(videos = listOf(episode))
        meta.respond(ContentType.Series, "tt5", Outcome.Success(detail))
        chooseWithOrigin("tt5:2:3")
        viewModel(PlayerRequest(ContentType.Series, "tt5:2:3", "Severance")).state.observe {
            assertEquals(Headline("Who Is Alive?", "Severance · S2, E3"), expectMostRecentItem().headline)
        }

        assertEquals(Headline("Dune", null), headlineOf(VideoInfo("tt1", "tt1", "Dune", null, null, null)))
        val untitled = VideoInfo("tt5:1:4", "tt5", "Severance", null, null, EpisodeInfo(1, 4, null))
        assertEquals(Headline("Severance", "S1, E4"), headlineOf(untitled))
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
            refuseLinkForGood(403)

            val failure = expectMostRecentItem().failure
            assertEquals(FailureKind.LinkExpired, failure?.kind)
            assertEquals("RealDebrid says the link has expired. The next best release is ready.", failure?.message)
            assertEquals("18:00", failure?.resumeAt)
            assertEquals("Dune.2021.1080p", failure?.next?.fileName)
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
            refuseLinkForGood(403)
            expectMostRecentItem()

            model.moments.onPlayAlternative()

            // The first start, the quiet retry of the refused link, and the next best release.
            assertEquals(3, controller.prepared.size)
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
            refuseLinkForGood(404)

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
}
