package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.model.PlayerChoices
import codes.afk.velvet.core.model.TitleChoices
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.testing.report
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tuning, the lock, the gestures and the stats. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerTuningTest : MomentsTestBase() {
    // --- tuning ---------------------------------------------------------------------------------------------------

    @Test
    fun `the speed goes to the player and is kept for the session`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            model.tuning.onSetSpeed(1.25f)

            assertEquals(1.25f, expectMostRecentItem().tuning.speed, 0f)
            assertTrue("adjust(1.25, 0, 0)" in controller.commands)
        }
    }

    @Test
    fun `the picture fit is kept per title`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            model.tuning.onSetFit(PictureFit.Crop239)

            assertEquals(PictureFit.Crop239, expectMostRecentItem().tuning.fit)
        }
        assertEquals(PictureFit.Crop239, choices.choices.first().titles.getValue("tt1").fit)
    }

    @Test
    fun `what was kept for the title and the device is applied when the video starts`() = runPlayerTest {
        choices.setAudioDelay(-40)
        choices.setFit("tt1", PictureFit.Fill)
        choices.setSubtitleDelay("tt1", 120)
        chooseWithOrigin()

        viewModel().state.observe {
            val tuning = expectMostRecentItem().tuning
            assertEquals(TuningUi(fit = PictureFit.Fill, audioDelayMs = -40, subtitleDelayMs = 120), tuning)
            assertTrue("adjust(1.0, -40, 120)" in controller.commands)
        }
    }

    @Test
    fun `the delays move in ten millisecond steps, the audio one for the device and the subtitle one for the title`() =
        runPlayerTest {
            chooseWithOrigin()
            val model = viewModel()
            model.state.observe {
                model.tuning.onNudgeAudioDelay(-3)
                model.tuning.onNudgeSubtitleDelay(12)

                val tuning = expectMostRecentItem().tuning
                assertEquals(-30, tuning.audioDelayMs)
                assertEquals(120, tuning.subtitleDelayMs)
            }
            assertEquals(PlayerChoices(-30, mapOf("tt1" to TitleChoices(PictureFit.Fit, 120))), choices.choices.first())
        }

    @Test
    fun `a timed sleep timer pauses when it runs out and counts its minutes`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing()
            model.tuning.onSetSleep(SleepChoice.Minutes15)
            assertEquals(15, expectMostRecentItem().tuning.sleepMinutesLeft)

            testScheduler.advanceTimeBy(5 * 60_000L + 1)
            assertEquals(10, expectMostRecentItem().tuning.sleepMinutesLeft)

            testScheduler.advanceTimeBy(10 * 60_000L)
            assertEquals("pause", controller.commands.last())
            assertEquals(TuningUi(), expectMostRecentItem().tuning.copy(speed = 1f))
        }
    }

    @Test
    fun `choosing off cancels the sleep timer`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing()
            model.tuning.onSetSleep(SleepChoice.Minutes30)
            model.tuning.onSetSleep(SleepChoice.Off)
            testScheduler.advanceTimeBy(60 * 60_000L)

            assertFalse("pause" in controller.commands)
        }
    }

    @Test
    fun `the end of the episode timer is over when the episode ends`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing()
            model.tuning.onSetSleep(SleepChoice.EndOfEpisode)
            assertEquals(SleepChoice.EndOfEpisode, expectMostRecentItem().tuning.sleep)

            controller.report(PlaybackStatus.Ended)

            assertEquals(SleepChoice.Off, expectMostRecentItem().tuning.sleep)
        }
    }

    // --- lock -----------------------------------------------------------------------------------------------------

    @Test
    fun `a tap on the locked screen shows only the hint, which goes by itself`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing()
            model.controls.onLock()
            expectMostRecentItem()

            model.controls.onToggleControls()

            val hinted = expectMostRecentItem()
            assertTrue(hinted.lock.hintVisible)
            assertFalse(hinted.controlsVisible)

            testScheduler.advanceTimeBy(LOCK_HINT_MILLIS + 1)
            assertEquals(LockUi(locked = true), expectMostRecentItem().lock)
        }
    }

    @Test
    fun `holding the lock for a second unlocks, letting go sooner does not`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing()
            model.controls.onLock()
            model.controls.onToggleControls()
            expectMostRecentItem()

            model.controls.onUnlockPressed()
            assertTrue(expectMostRecentItem().lock.unlocking)
            testScheduler.advanceTimeBy(UNLOCK_HOLD_MILLIS - 100)
            model.controls.onUnlockReleased()
            testScheduler.advanceTimeBy(UNLOCK_HOLD_MILLIS)
            assertTrue(expectMostRecentItem().lock.locked)

            model.controls.onUnlockPressed()
            testScheduler.advanceTimeBy(UNLOCK_HOLD_MILLIS + 1)
            assertEquals(LockUi(), expectMostRecentItem().lock)
        }
    }

    // --- gestures -------------------------------------------------------------------------------------------------

    @Test
    fun `a double tap jumps ten seconds and the taps after it add up while the ripple lasts`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing(positionMs = 50_000)
            expectMostRecentItem()

            model.gestures.onDoubleTap(ScreenSide.Right)
            assertEquals(GestureUi.Seek(ScreenSide.Right, 10), expectMostRecentItem().gesture)

            testScheduler.advanceTimeBy(300)
            model.gestures.onTap(ScreenSide.Right)
            assertEquals(GestureUi.Seek(ScreenSide.Right, 20), expectMostRecentItem().gesture)
            testScheduler.advanceTimeBy(300)
            model.gestures.onTap(ScreenSide.Right)
            assertEquals(GestureUi.Seek(ScreenSide.Right, 30), expectMostRecentItem().gesture)
            assertEquals(
                listOf("seekBy(10000)", "seekBy(10000)", "seekBy(10000)"),
                controller.commands.filter { "seekBy" in it },
            )

            testScheduler.advanceTimeBy(SEEK_STREAK_MILLIS + 1)
            assertNull(expectMostRecentItem().gesture)
        }
    }

    @Test
    fun `a tap after the ripple is gone shows or hides the controls again`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing()
            val shown = expectMostRecentItem().controlsVisible

            model.gestures.onTap(ScreenSide.Left)

            assertEquals(!shown, expectMostRecentItem().controlsVisible)
            assertTrue(controller.commands.none { "seekBy" in it })
        }
    }

    @Test
    fun `a swipe shows the level it changes, which fades`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            model.gestures.onLevelChange(LevelKind.Brightness, 0.64f)
            assertEquals(GestureUi.Level(LevelKind.Brightness, 64), expectMostRecentItem().gesture)

            testScheduler.advanceTimeBy(LEVEL_HUD_MILLIS + 1)
            assertNull(expectMostRecentItem().gesture)
        }
    }

    @Test
    fun `no gesture does anything while the screen is locked`() = runPlayerTest {
        chooseWithOrigin()
        val model = viewModel()
        model.state.observe {
            playing()
            model.controls.onLock()
            expectMostRecentItem()

            model.gestures.onDoubleTap(ScreenSide.Right)
            model.gestures.onLevelChange(LevelKind.Volume, 0.2f)

            assertTrue(controller.commands.none { "seekBy" in it })
            assertNull(expectMostRecentItem().gesture)
        }
    }

    // --- skip intro and stats -------------------------------------------------------------------------------------

    @Test
    fun `a video without chapters has no timing for its intro, so the skip pill never shows`() = runPlayerTest {
        chooseWithOrigin()
        viewModel().state.observe {
            playing()
            testScheduler.advanceTimeBy(60_000)

            assertNull(expectMostRecentItem().skip)
        }
    }

    @Test
    fun `the stats say what the screen makes of a Dolby Vision picture`() {
        val rows =
            statsOf(
                diagnostics.copy(
                    video =
                        diagnostics.video?.copy(
                            hdr = codes.afk.velvet.core.playback.HdrFormat.DOLBY_VISION,
                            dolbyVisionProfile = "8.1",
                        ),
                    displayHdrFormats = setOf(codes.afk.velvet.core.playback.HdrFormat.HDR10),
                )
            )

        assertEquals("Dolby Vision 8.1 → HDR10", rows.first { it.label == "Picture" }.value)
        assertEquals("0 frames", rows.first { it.label == "Dropped" }.value)
    }

    @Test
    fun `the stats say a Dolby Vision stream plays its base layer when no Dolby Vision decoder takes it`() {
        fun picture(display: Set<codes.afk.velvet.core.playback.HdrFormat>) =
            statsOf(
                    diagnostics.copy(
                        video =
                            diagnostics.video?.copy(
                                hdr = codes.afk.velvet.core.playback.HdrFormat.DOLBY_VISION,
                                dolbyVisionProfile = "7",
                                baseLayerOnly = true,
                                decoderName = "c2.qti.hevc.decoder",
                            ),
                        displayHdrFormats = display,
                    )
                )
                .associate { it.label to it.value }

        val hdr10 = setOf(codes.afk.velvet.core.playback.HdrFormat.HDR10)
        assertEquals("Dolby Vision 7 → HDR10 base layer", picture(hdr10)["Picture"])
        assertEquals("c2.qti.hevc.decoder", picture(hdr10)["Video decoder"])
        assertEquals(
            "Dolby Vision 7 → HDR10 base layer → SDR",
            picture(setOf(codes.afk.velvet.core.playback.HdrFormat.DOLBY_VISION))["Picture"],
        )
    }

    @Test
    fun `the stats say a profile 7 stream is converted to 8_1, and by which libdovi`() {
        fun stats(display: Set<codes.afk.velvet.core.playback.HdrFormat>) =
            statsOf(
                    diagnostics.copy(
                        video =
                            diagnostics.video?.copy(
                                hdr = codes.afk.velvet.core.playback.HdrFormat.DOLBY_VISION,
                                dolbyVisionProfile = "7",
                                decoderName = "c2.dolby.decoder.hevc",
                                dolbyVisionConversion =
                                    codes.afk.velvet.core.playback.DolbyVisionConversion("8.1", "libdovi 3.4.0"),
                            ),
                        displayHdrFormats = display,
                    )
                )
                .associate { it.label to it.value }

        val dolbyVisionScreen = stats(setOf(codes.afk.velvet.core.playback.HdrFormat.DOLBY_VISION))
        assertEquals("Dolby Vision 7 → 8.1 (converted)", dolbyVisionScreen["Picture"])
        assertEquals("libdovi 3.4.0", dolbyVisionScreen["Converter"])
        assertEquals(
            "Dolby Vision 7 → 8.1 (converted) → HDR10",
            stats(setOf(codes.afk.velvet.core.playback.HdrFormat.HDR10))["Picture"],
        )
        assertNull(statsOf(diagnostics).associate { it.label to it.value }["Converter"])
    }
}
