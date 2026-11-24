package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.PlayerState
import codes.afk.velvet.core.testing.report
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Skip intro and recap as the playhead moves; the picture-in-picture window; the viewer's subtitle style. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerSkipAndWindowTest : MomentsTestBase() {
    private val chapters =
        listOf(
            Chapter("Previously on", 0),
            Chapter("Story", 45_000),
            Chapter("Opening", 120_000),
            Chapter("Act 1", 200_000),
        )

    private fun playingWithChapters(positionMs: Long) {
        controller.positionMs = positionMs
        controller.report(PlayerState(PlaybackStatus.Playing, durationMs = 3_000_000, chapters = chapters))
    }

    /** One more look at the playhead: the tick due at the end of the wait is run too. */
    private fun TestScope.nextLook() = testScheduler.advanceTimeBy(SKIP_TICK_MILLIS + 1)

    // --- skip intro and recap -------------------------------------------------------------------------------------

    @Test
    fun `inside an intro chapter the pill offers to skip to its end, and goes once the film is past it`() =
        runPlayerTest {
            chooseWithOrigin()
            viewModel().state.observe {
                playingWithChapters(positionMs = 30_000)
                nextLook()
                assertEquals(SkipUi(SkipKind.Recap, 45_000), expectMostRecentItem().skip)

                controller.positionMs = 60_000
                nextLook()
                assertNull(expectMostRecentItem().skip)

                controller.positionMs = 125_000
                nextLook()
                assertEquals(SkipUi(SkipKind.Intro, 200_000), expectMostRecentItem().skip)
            }
        }

    @Test
    fun `skipping seeks to the chapter's end and the pill goes at once`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playingWithChapters(positionMs = 130_000)
            nextLook()
            assertEquals(SkipKind.Intro, expectMostRecentItem().skip?.kind)

            model.moments.onSkip()

            assertTrue("seekTo(200000)" in controller.commands)
            assertNull(expectMostRecentItem().skip)
            testScheduler.advanceTimeBy(SKIP_TICK_MILLIS * 4 + 1)
            assertNull(model.state.value.skip)
        }
    }

    // --- picture in picture ---------------------------------------------------------------------------------------

    @Test
    fun `in the picture-in-picture window there are no controls and no panel, and back on the full screen there are`() =
        runPlayerTest {
            chooseWithOrigin()
            val model = viewModel()
            model.state.observe {
                playing()
                model.controls.onOpenPanel(PlayerPanel.Speed)

                model.controls.onPictureInPicture(true)
                val inWindow = expectMostRecentItem()
                assertTrue(inWindow.pip)
                assertFalse(inWindow.controlsVisible)
                assertEquals(PlayerPanel.None, inWindow.panel)

                model.controls.onPictureInPicture(false)
                val back = expectMostRecentItem()
                assertFalse(back.pip)
                assertTrue(back.controlsVisible)
            }
        }

    @Test
    fun `the picture's shape reaches the screen for the window to take`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            controller.report(PlayerState(PlaybackStatus.Playing, 100_000, videoAspectRatio = 2.39f))

            assertEquals(2.39f, expectMostRecentItem().videoAspect)
        }
    }

    @Test
    fun `the window closed stops the screen, so the film pauses and where it was is saved`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        playing(positionMs = 42_000)

        model.onStopped()
        store.clear()

        assertEquals(PlaybackStatus.Paused, controller.playerState.status)
        assertEquals(42_000L, saved()?.position?.inWholeMilliseconds)
    }

    // --- subtitle style -------------------------------------------------------------------------------------------

    @Test
    fun `the viewer's subtitle style reaches the screen and follows a change`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            assertEquals(SubtitleStyle(), expectMostRecentItem().subtitleStyle)

            preferences.update { it.copy(subtitleStyle = SubtitleStyle(edge = SubtitleEdge.Box)) }

            assertEquals(SubtitleEdge.Box, expectMostRecentItem().subtitleStyle.edge)
        }
    }
}
