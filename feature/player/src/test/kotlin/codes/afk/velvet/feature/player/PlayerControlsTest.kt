package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.PlaybackError
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.TrackId
import codes.afk.velvet.core.testing.report
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen
internal class PlayerControlsTest : PlayerViewModelTestBase() {
    // --- controls -------------------------------------------------------------------------------------------------

    @Test
    fun `the controls start shown and hide three seconds after playback starts`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            assertTrue(expectMostRecentItem().controlsVisible)
            playing()
            assertTrue(expectMostRecentItem().controlsVisible)

            testScheduler.advanceTimeBy(2_999)
            expectNoEvents()
            testScheduler.advanceTimeBy(2)
            assertFalse(expectMostRecentItem().controlsVisible)
        }
    }

    @Test
    fun `touching the controls starts the three seconds again`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing()
            expectMostRecentItem()
            testScheduler.advanceTimeBy(2_000)

            model.controls.onInteraction()
            testScheduler.advanceTimeBy(2_000)
            expectNoEvents()
            testScheduler.advanceTimeBy(1_001)
            assertFalse(expectMostRecentItem().controlsVisible)
        }
    }

    @Test
    fun `the controls stay while paused, buffering or failed`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            controller.report(PlaybackStatus.Paused)
            testScheduler.advanceTimeBy(10_000)
            assertTrue(expectMostRecentItem().controlsVisible)

            controller.report(PlaybackStatus.Error(PlaybackError.Network))
            testScheduler.advanceTimeBy(10_000)
            assertTrue(expectMostRecentItem().controlsVisible)
        }
    }

    @Test
    fun `pausing brings the controls back`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            playing()
            testScheduler.advanceTimeBy(3_001)
            assertFalse(expectMostRecentItem().controlsVisible)

            controller.report(PlaybackStatus.Paused)
            assertTrue(expectMostRecentItem().controlsVisible)
        }
    }

    @Test
    fun `a tap shows hidden controls and hides shown ones`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing()
            model.controls.onToggleControls()
            assertFalse(expectMostRecentItem().controlsVisible)
            model.controls.onToggleControls()
            assertTrue(expectMostRecentItem().controlsVisible)
        }
    }

    @Test
    fun `controls do not hide while the viewer is scrubbing`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing()
            expectMostRecentItem()
            model.transport.onScrubStart()
            testScheduler.advanceTimeBy(10_000)
            expectNoEvents()

            model.transport.onScrubEnd(40_000)
            assertEquals("seekTo(40000)", controller.commands.last())
            testScheduler.advanceTimeBy(3_001)
            assertFalse(expectMostRecentItem().controlsVisible)
        }
    }

    @Test
    fun `the centre button pauses what plays and plays what is paused`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing()
            model.transport.onTogglePlayPause()
            assertEquals(PlaybackUi.Paused, expectMostRecentItem().playback)
            model.transport.onTogglePlayPause()
            assertEquals(PlaybackUi.Playing, expectMostRecentItem().playback)
        }
    }

    @Test
    fun `a video that ended plays again from the start`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            controller.report(PlaybackStatus.Ended)
            model.transport.onTogglePlayPause()

            assertEquals(listOf("seekTo(0)", "play"), controller.commands.takeLast(2))
        }
    }

    @Test
    fun `a seek asks the engine to move by that much`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            model.transport.onSeekBy(-10_000)
            assertEquals("seekBy(-10000)", controller.commands.last())
        }
    }

    @Test
    fun `the pickers list the tracks, with Off first for subtitles`() = runPlayerTest {
        choose()
        viewModel().state.observe {
            expectMostRecentItem()
            reportTracks()
            val state = expectMostRecentItem()

            assertEquals(listOf("English · DD+ 5.1", "French · AC-3 5.1"), state.audioTracks.map { it.label })
            assertEquals(listOf("Off", "English"), state.subtitleTracks.map { it.label })
            assertEquals("English · DD+ 5.1", state.audioLabel)
            assertEquals("Off", state.subtitleLabel)
        }
    }

    @Test
    fun `choosing an audio track tells the engine and closes the panel`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            reportTracks()
            model.controls.onOpenPanel(PlayerPanel.Audio)
            assertEquals(PlayerPanel.Audio, expectMostRecentItem().panel)

            model.transport.onSelectAudio(TrackId(1, 1))

            assertEquals("selectAudioTrack(1, 1)", controller.commands.last())
            assertEquals(PlayerPanel.None, expectMostRecentItem().panel)
        }
    }

    @Test
    fun `choosing a subtitle track, or Off, tells the engine`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            reportTracks()
            model.transport.onSelectSubtitle(TrackId(2, 0))
            assertEquals("selectSubtitleTrack(2, 0)", controller.commands.last())

            model.transport.onSelectSubtitle(null)
            assertEquals("selectSubtitleTrack(null)", controller.commands.last())
        }
    }

    @Test
    fun `an open panel keeps the controls from hiding`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing()
            model.controls.onOpenPanel(PlayerPanel.Subtitles)
            expectMostRecentItem()

            testScheduler.advanceTimeBy(10_000)
            expectNoEvents()

            model.controls.onClosePanel()
            testScheduler.advanceTimeBy(3_001)
            assertFalse(expectMostRecentItem().controlsVisible)
        }
    }

    @Test
    fun `a panel opened from another goes back to it, and then closes`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            model.controls.onOpenPanel(PlayerPanel.Menu)
            model.controls.onOpenPanel(PlayerPanel.Sleep)
            expectMostRecentItem().let {
                assertEquals(PlayerPanel.Sleep, it.panel)
                assertEquals(PlayerPanel.Menu, it.panelFrom)
            }

            model.controls.onPanelBack()
            expectMostRecentItem().let {
                assertEquals(PlayerPanel.Menu, it.panel)
                assertEquals(PlayerPanel.None, it.panelFrom)
            }

            model.controls.onPanelBack()
            assertEquals(PlayerPanel.None, expectMostRecentItem().panel)
        }
    }

    @Test
    fun `a delay opened from the audio goes back to the audio, and a panel opened by itself has nowhere to go back`() =
        runPlayerTest {
            choose()
            val model = viewModel()
            model.state.observe {
                expectMostRecentItem()
                model.controls.onOpenPanel(PlayerPanel.Audio)
                assertEquals(PlayerPanel.None, expectMostRecentItem().panelFrom)
                model.controls.onOpenPanel(PlayerPanel.AudioDelay)
                assertEquals(PlayerPanel.Audio, expectMostRecentItem().panelFrom)

                model.controls.onClosePanel()
                expectMostRecentItem().let {
                    assertEquals(PlayerPanel.None, it.panel)
                    assertEquals(PlayerPanel.None, it.panelFrom)
                }
                model.controls.onOpenPanel(PlayerPanel.Speed)
                assertEquals(PlayerPanel.None, expectMostRecentItem().panelFrom)
            }
        }

    // --- lock -----------------------------------------------------------------------------------------------------

    @Test
    fun `locking hides the controls and closes panels`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            model.controls.onOpenPanel(PlayerPanel.Menu)
            model.controls.onLock()

            val state = expectMostRecentItem()
            assertTrue(state.locked)
            assertFalse(state.controlsVisible)
            assertEquals(PlayerPanel.None, state.panel)
        }
    }

    @Test
    fun `while locked touches do nothing`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing()
            model.controls.onLock()
            val locked = expectMostRecentItem()
            val commands = controller.commands.toList()

            model.controls.onToggleControls()
            model.controls.onInteraction()
            model.transport.onSeekBy(10_000)
            model.transport.onTogglePlayPause()
            model.controls.onOpenPanel(PlayerPanel.Audio)
            model.transport.onStartOver()

            assertEquals(commands, controller.commands)
            // The one thing a touch on the locked screen does is show its hint.
            assertEquals(locked.copy(lock = LockUi(locked = true, hintVisible = true)), model.state.value)
        }
    }

    @Test
    fun `unlocking gives the touches back, with the controls shown`() = runPlayerTest {
        choose()
        val model = viewModel()
        model.state.observe {
            expectMostRecentItem()
            playing()
            model.controls.onLock()
            expectMostRecentItem()

            model.controls.onUnlockPressed()
            testScheduler.advanceTimeBy(UNLOCK_HOLD_MILLIS + 1)

            val state = expectMostRecentItem()
            assertFalse(state.lock.locked)
            assertTrue(state.controlsVisible)
        }
    }
}
