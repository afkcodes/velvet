package codes.afk.velvet.feature.player

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.report
import codes.afk.velvet.core.testing.subtitle
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen
internal class PlayerPlaybackTest : PlayerViewModelTestBase() {
    @Test
    fun `without a chosen release there is nothing to play and the player says so`() = runPlayerTest {
        val model = viewModel()

        model.state.observe { assertEquals(PlaybackUi.NoStream, expectMostRecentItem().playback) }
        assertTrue(controller.prepared.isEmpty())
    }

    @Test
    fun `a release chosen for another video is not played`() = runPlayerTest {
        choose(videoId = "tt2")

        viewModel().state.observe { assertEquals(PlaybackUi.NoStream, expectMostRecentItem().playback) }
    }

    @Test
    fun `the chosen release is prepared with its headers, subtitles and languages, and starts playing`() =
        runPlayerTest {
            val own = subtitle("eng")
            choose(subtitles = listOf(own))

            viewModel().state.observe {
                expectMostRecentItem()
                val prepared = controller.prepared.single()
                assertEquals("Dune", prepared.title)
                assertEquals(listOf(own), prepared.subtitles)
                assertEquals(listOf("eng", "en"), prepared.preferredAudioLanguages)
                assertEquals(listOf("eng", "en"), prepared.preferredSubtitleLanguages)
                assertEquals(0L, prepared.startPositionMs)
                assertEquals(listOf("prepare", "play"), controller.commands)
            }
        }

    @Test
    fun `the state and the request never print the link`() = runPlayerTest {
        choose()

        viewModel().state.observe {
            val state = expectMostRecentItem()
            assertFalse(state.toString().contains("secret"))
            assertFalse(controller.prepared.single().toString().contains("secret"))
        }
    }

    @Test
    fun `subtitles from the add-ons in the preferred languages are added to the stream's own`() = runPlayerTest {
        val own = subtitle("spa", url = "https://subs.example.net/own.srt")
        val english = subtitle("eng", url = "https://subs.example.net/en.srt")
        val french = subtitle("fra", url = "https://subs.example.net/fr.srt")
        subtitles.outcome = Outcome.Success(mapOf("eng" to listOf(english), "fra" to listOf(french)))
        choose(subtitles = listOf(own))

        viewModel().state.observe {
            expectMostRecentItem()
            assertEquals(listOf(own, english), controller.prepared.single().subtitles)
        }
        assertEquals(listOf("tt1"), subtitles.requests)
    }

    @Test
    fun `playback starts without add-on subtitles when they fail`() = runPlayerTest {
        subtitles.outcome = Outcome.Failure(codes.afk.velvet.core.common.DomainError.Timeout)
        choose()

        viewModel().state.observe {
            expectMostRecentItem()
            assertEquals(1, controller.prepared.size)
        }
    }

    @Test
    fun `the engine's status is the screen's status`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            controller.report(PlaybackStatus.Buffering(40))
            assertEquals(PlaybackUi.Starting(40), expectMostRecentItem().playback)

            playing(durationMs = 90_000)
            val state = expectMostRecentItem()
            assertEquals(PlaybackUi.Playing, state.playback)
            assertEquals(90_000L, state.durationMs)
        }
    }

    @Test
    fun `the title and the episode come from the add-on's detail`() = runPlayerTest {
        val episode = Video("tt5:2:3", "Who Is Alive?", 2, 3, null, null, null)
        meta.respond(
            ContentType.Series,
            "tt5",
            Outcome.Success(metaDetail("tt5", "Severance", ContentType.Series).copy(videos = listOf(episode))),
        )
        choose("tt5:2:3")

        viewModel(PlayerRequest(ContentType.Series, "tt5:2:3", "Severance")).state.observe {
            val state = expectMostRecentItem()
            assertEquals("Severance", state.title)
            assertEquals("S2 · E3 · Who Is Alive?", state.episode)
        }
    }

    // --- resume ---------------------------------------------------------------------------------------------------

    @Test
    fun `a video the viewer began opens paused on its place and offers to resume or start over`() = runPlayerTest {
        progress.record("tt1", watchedTitle("tt1"), position = 18.minutes + 12.seconds, duration = 100.minutes)
        choose()

        viewModel().state.observe {
            val state = expectMostRecentItem()
            assertEquals((18 * 60 + 12) * 1_000L, controller.prepared.single().startPositionMs)
            assertEquals(listOf("prepare"), controller.commands)
            assertEquals(ResumePrompt(null, "Dune", "You stopped 18 minutes in.", "18:12"), state.resume)
            assertNull(state.starting)
        }
    }

    @Test
    fun `the prompt for an episode names the series and the episode`() = runPlayerTest {
        val episode = Video("tt5:2:3", "Who Is Alive?", 2, 3, null, null, null)
        meta.respond(
            ContentType.Series,
            "tt5",
            Outcome.Success(metaDetail("tt5", "Severance", ContentType.Series).copy(videos = listOf(episode))),
        )
        progress.record(
            "tt5:2:3",
            watchedTitle("tt5", ContentType.Series),
            position = 18.minutes,
            duration = 49.minutes,
        )
        choose("tt5:2:3")

        viewModel(PlayerRequest(ContentType.Series, "tt5:2:3", "Severance")).state.observe {
            val prompt = expectMostRecentItem().resume
            assertEquals(
                ResumePrompt("Severance · S2, E3", "Who Is Alive?", "You stopped 18 minutes in.", "18:00"),
                prompt,
            )
        }
    }

    @Test
    fun `resuming plays from the saved place and takes the prompt away`() = runPlayerTest {
        progress.record("tt1", watchedTitle("tt1"), position = 10.minutes, duration = 100.minutes)
        choose()
        val model = viewModel()

        model.state.observe {
            expectMostRecentItem()
            model.transport.onResume()

            assertEquals(listOf("prepare", "play"), controller.commands)
            assertNull(expectMostRecentItem().resume)
        }
    }

    @Test
    fun `starting over goes back to the beginning, plays and takes the prompt away`() = runPlayerTest {
        progress.record("tt1", watchedTitle("tt1"), position = 10.minutes, duration = 100.minutes)
        choose()
        val model = viewModel()

        model.state.observe {
            expectMostRecentItem()
            model.transport.onStartOver()

            assertEquals(listOf("prepare", "seekTo(0)", "play"), controller.commands)
            assertNull(expectMostRecentItem().resume)
        }
    }

    @Test
    fun `with Ask before resuming off a begun video plays from its saved place, without the prompt`() = runPlayerTest {
        preferences.update { it.copy(playback = it.playback.copy(askBeforeResuming = false)) }
        progress.record("tt1", watchedTitle("tt1"), position = 10.minutes, duration = 100.minutes)
        choose()

        viewModel().state.observe {
            val state = expectMostRecentItem()
            assertEquals(10 * 60_000L, controller.prepared.single().startPositionMs)
            assertEquals(listOf("prepare", "play"), controller.commands)
            assertNull(state.resume)
        }
    }

    @Test
    fun `a video with no saved place starts at 0 and plays, asking nothing`() = runPlayerTest {
        choose()

        viewModel().state.observe {
            assertNull(expectMostRecentItem().resume)
            assertEquals(0L, controller.prepared.single().startPositionMs)
            assertEquals(listOf("prepare", "play"), controller.commands)
        }
    }

    @Test
    fun `a video with no saved place starts at 0 with Ask before resuming off too`() = runPlayerTest {
        preferences.update { it.copy(playback = it.playback.copy(askBeforeResuming = false)) }
        choose()

        viewModel().state.observe {
            assertNull(expectMostRecentItem().resume)
            assertEquals(0L, controller.prepared.single().startPositionMs)
        }
    }

    @Test
    fun `a video watched to the end starts from the beginning`() = runPlayerTest {
        progress.record("tt1", watchedTitle("tt1"), position = 95.minutes, duration = 100.minutes)
        choose()

        viewModel().state.observe {
            val state = expectMostRecentItem()
            assertEquals(0L, controller.prepared.single().startPositionMs)
            assertNull(state.resume)
        }
    }

    // --- saving progress ------------------------------------------------------------------------------------------

    @Test
    fun `progress is saved every ten seconds while playing`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 12_000)
            expectMostRecentItem()
            assertNull(saved())

            testScheduler.advanceTimeBy(10_001)
            assertEquals(12.seconds, saved()?.position)
            assertEquals(100.seconds, saved()?.duration)

            controller.report(PlaybackProgress(25_000, 30_000, 100_000))
            testScheduler.advanceTimeBy(10_000)
            assertEquals(25.seconds, saved()?.position)
        }
    }

    @Test
    fun `nothing is saved before playback has started`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            controller.report(PlaybackStatus.Buffering(10))
            testScheduler.advanceTimeBy(30_000)
            assertNull(saved())
        }
    }

    @Test
    fun `nothing is saved while paused except the moment it pauses`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 40_000)
            controller.report(PlaybackStatus.Paused)
            assertEquals(40.seconds, saved()?.position)

            controller.report(PlaybackProgress(55_000, 60_000, 100_000))
            testScheduler.advanceTimeBy(30_000)
            assertEquals(40.seconds, saved()?.position)
        }
    }

    @Test
    fun `from ninety percent the video is watched and leaves continue watching`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 50_000)
            testScheduler.advanceTimeBy(10_001)
            assertEquals(1, progress.continueWatching().first().size)

            controller.report(PlaybackProgress(91_000, 95_000, 100_000))
            testScheduler.advanceTimeBy(10_000)

            assertEquals(91.seconds, saved()?.position)
            assertTrue(progress.continueWatching().first().isEmpty())
        }
    }

    @Test
    fun `reaching the end saves the whole video as watched`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 70_000)
            controller.report(PlaybackStatus.Ended)

            assertEquals(100.seconds, saved()?.position)
            assertTrue(progress.continueWatching().first().isEmpty())
        }
    }

    @Test
    fun `leaving pauses, saves, and only then goes on`() = runPlayerTest {
        choose()
        val model = viewModel()
        var left = false
        model.state.observe {
            expectMostRecentItem()
            playing(positionMs = 33_000)

            model.onLeave { left = true }

            assertTrue(left)
            assertEquals(33.seconds, saved()?.position)
            assertEquals("pause", controller.commands.last())
        }
    }

    @Test
    fun `stopping the screen pauses and saves`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing(positionMs = 21_000)

            model.onStopped()

            assertEquals("pause", controller.commands.last())
            assertEquals(21.seconds, saved()?.position)
        }
    }

    @Test
    fun `the saved title carries the poster of the add-on's detail`() = runPlayerTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            playing(positionMs = 20_000)
            testScheduler.advanceTimeBy(10_001)

            val title = saved()!!.title
            assertEquals("Dune", title.name)
            assertEquals("https://img.example.net/tt1.jpg", title.poster)
            assertEquals("tt1", title.id)
        }
    }

    @Test
    fun `leaving the screen releases the player`() = runPlayerTest {
        choose()

        viewModel()

        store.clear()

        assertTrue(controller.released)
    }
}
