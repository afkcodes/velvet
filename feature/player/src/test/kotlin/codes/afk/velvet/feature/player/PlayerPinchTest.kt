package codes.afk.velvet.feature.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import codes.afk.velvet.core.designsystem.phone.velvetTap
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.PictureArea
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.Level
import codes.afk.velvet.feature.player.ui.phone.LevelControls
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * Two fingers on the film, on the POCO turned on its side, over a 16:9 film with no bars (Fill is 1.25 times Fit): the
 * picture goes with them between Fit and Fill, and nothing else on the film does.
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class PlayerPinchTest : ScreenshotTest() {
    private val recorder = RecordingActions()
    private val film = PhoneSamples.playing.copy(controlsVisible = false)
    private var state by mutableStateOf(film)
    private var live = phoneLive(bars = PictureArea.Whole)
    private val ticks = mutableListOf<HapticFeedbackType>()
    private var brightness = HALF
    private var volume = HALF
    private val levels = LevelControls(Level({ brightness }, { brightness = it }), Level({ volume }, { volume = it }))

    private fun show(shown: PlayerUiState = film, live: PreviewLive = this.live) {
        state = shown
        this.live = live
        val haptics = felt(ticks)
        compose.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, live, recorder.actions, levels) }
            }
        }
        compose.waitForIdle()
    }

    /** The phone's haptics, kept in [taps]. */
    private fun felt(taps: MutableList<HapticFeedbackType>) =
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                taps += hapticFeedbackType
            }
        }

    /** Touches the film. */
    private fun touch(block: TouchInjectionScope.() -> Unit) =
        compose.onNodeWithTag("screen:player").performTouchInput(block)

    /** Two fingers come down about the middle of the film, [apart] of its width from each other. */
    private fun TouchInjectionScope.fingers(apart: Float) {
        down(0, Offset(width * (HALF - apart / 2f), height * HALF))
        down(1, Offset(width * (HALF + apart / 2f), height * HALF))
    }

    /** They go to [apart] in [steps] moves over [millis]. */
    private fun TouchInjectionScope.goTo(apart: Float, from: Float, steps: Int = STEPS, millis: Long = SLOWLY) {
        for (step in 1..steps) {
            val now = from + (apart - from) * step / steps
            updatePointerTo(0, Offset(width * (HALF - now / 2f), height * HALF))
            updatePointerTo(1, Offset(width * (HALF + now / 2f), height * HALF))
            move(millis / steps)
        }
    }

    private fun TouchInjectionScope.lift() {
        advanceEventTime(REST)
        move()
        up(0)
        up(1)
    }

    /** How wide the film is laid out, in shares of the screen's width. */
    private fun wide(): Float {
        val frame = compose.onAllNodesWithTag("preview:frame").onFirst().fetchSemanticsNode()
        return frame.size.width / compose.onNodeWithTag("screen:player").fetchSemanticsNode().size.width.toFloat()
    }

    @Test
    fun `fingers parting take the picture with them from Fit to Fill, and set it`() {
        show()
        assertEquals(FIT, wide(), DELTA)

        touch { fingers(apart = .3f) }
        touch { goTo(.36f, from = .3f) }
        val between = wide()
        assertTrue("between Fit and Fill: $between", between > FIT + DELTA && between < FILL - DELTA)
        assertEquals("nothing is chosen while the fingers are down", emptyList<String>(), recorder.calls)
        touch { goTo(.6f, from = .36f) }
        assertEquals("never past Fill", FILL, wide(), DELTA)
        touch { lift() }
        compose.waitForIdle()

        assertEquals(listOf("fit(Fill)"), recorder.calls)
        val velvets = mutableListOf<HapticFeedbackType>()
        felt(velvets).velvetTap()
        assertEquals("Velvet's one haptic, once", velvets, ticks)
    }

    @Test
    fun `fingers closing take it from Fill back to Fit, and set it`() {
        show(film.copy(tuning = TuningUi(fit = PictureFit.Fill)))
        assertEquals(FILL, wide(), DELTA)

        touch {
            fingers(apart = .6f)
            goTo(.3f, from = .6f)
        }
        assertEquals("never past Fit", FIT, wide(), DELTA)
        touch { lift() }
        compose.waitForIdle()

        assertEquals(listOf("fit(Fit)"), recorder.calls)
        assertEquals(1, ticks.size)
    }

    @Test
    fun `a small slow pinch goes back where it was, and sets nothing`() {
        show()

        touch {
            fingers(apart = .4f)
            goTo(.44f, from = .4f)
        }
        assertTrue("it moved: ${wide()}", wide() > FIT + DELTA)
        touch { lift() }
        compose.waitForIdle()

        assertEquals(FIT, wide(), DELTA)
        assertEquals(emptyList<String>(), recorder.calls)
        assertEquals(0, ticks.size)
    }

    @Test
    fun `a small fast pinch goes the way the fingers were going, with one tick as the picture passes half way`() {
        show()

        touch {
            fingers(apart = .4f)
            goTo(.46f, from = .4f, steps = 3, millis = 48)
            up(0)
            up(1)
        }
        compose.waitForIdle()

        assertEquals(listOf("fit(Fill)"), recorder.calls)
        assertEquals(1, ticks.size)
    }

    @Test
    fun `settled, the picture is let go of as the state says what was chosen, and stays as it was`() {
        show()

        touch {
            fingers(apart = .3f)
            goTo(.6f, from = .3f)
            lift()
        }
        state = film.copy(tuning = TuningUi(fit = PictureFit.Fill))
        compose.waitForIdle()

        assertEquals(FILL, wide(), DELTA)
        assertEquals("the fit alone holds it now", false, live.zoom.isHeld)
    }

    @Test
    fun `a pinch up and down an edge moves no level, taps nothing and seeks nothing, nor does the finger left after`() {
        show()

        touch {
            // Straight up and down the left edge, where the first finger alone would change the brightness.
            down(0, Offset(width * .1f, height * .5f))
            down(1, Offset(width * .1f, height * .7f))
            for (step in 1..STEPS) {
                updatePointerTo(0, Offset(width * .1f, height * (.5f - .02f * step)))
                updatePointerTo(1, Offset(width * .1f, height * (.7f + .02f * step)))
                move(FRAME)
            }
            up(1)
            for (step in 1..STEPS) {
                updatePointerTo(0, Offset(width * .1f, height * (.3f - .02f * step)))
                move(FRAME)
            }
            up(0)
        }
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WAIT)
        compose.waitForIdle()

        assertEquals(HALF, brightness, 0f)
        assertEquals(HALF, volume, 0f)
        assertEquals("the pinch, and nothing else", listOf("fit(Fill)"), recorder.calls)
    }

    @Test
    fun `two fingers that only touch the film do nothing`() {
        show()

        touch {
            fingers(apart = .3f)
            advanceEventTime(FRAME)
            up(1)
            up(0)
        }
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WAIT)
        compose.waitForIdle()

        assertEquals(emptyList<String>(), recorder.calls)
        assertEquals(FIT, wide(), DELTA)
    }

    @Test
    fun `one finger's swipe changes its level and never the picture`() {
        show()

        touch {
            down(Offset(width * .1f, height * .8f))
            for (step in 1..STEPS) {
                updatePointerTo(0, Offset(width * .1f, height * (.8f - .05f * step)))
                move(FRAME)
            }
        }
        assertEquals(FIT, wide(), DELTA)
        touch { up() }
        compose.waitForIdle()

        assertTrue("brightness $brightness", brightness > HALF)
        assertTrue("${recorder.calls}", recorder.calls.all { it.startsWith("level(") })
    }

    @Test
    fun `a second finger on a swipe already changing a level leaves it a swipe`() {
        show()

        touch {
            down(0, Offset(width * .1f, height * .8f))
            for (step in 1..STEPS) {
                updatePointerTo(0, Offset(width * .1f, height * (.8f - .03f * step)))
                move(FRAME)
            }
            down(1, Offset(width * .5f, height * .5f))
            for (step in 1..STEPS) {
                updatePointerTo(1, Offset(width * (.5f + .04f * step), height * .5f))
                move(FRAME)
            }
        }
        assertEquals(FIT, wide(), DELTA)
        touch {
            up(0)
            up(1)
        }
        compose.waitForIdle()

        assertTrue("${recorder.calls}", recorder.calls.none { it.startsWith("fit(") })
    }

    @Test
    fun `a tap and a double tap are as they were`() {
        show()

        touch {
            down(Offset(width * .8f, height * HALF))
            up()
            advanceEventTime(DOUBLE_TAP_GAP)
            down(Offset(width * .8f, height * HALF))
            up()
        }
        compose.mainClock.advanceTimeBy(DOUBLE_TAP_WAIT)

        assertEquals(listOf("doubleTap(Right)"), recorder.calls)
    }

    @Test
    fun `a film that Fit already draws as large as Fill is not pinched`() {
        // A 2.39:1 film at 16:9: Fit takes its bars off the screen and fills the width, as Fill would.
        show(live = phoneLive(bars = PictureArea(0f, .128f, 1f, .872f)))
        val before = wide()

        pinchOut()

        assertEquals(before, wide(), 0f)
        assertEquals(emptyList<String>(), recorder.calls)
        assertEquals(false, live.zoom.isHeld)
    }

    @Test fun `nothing pinches a film under a menu`() = takesNoPinch(PhoneSamples.speed)

    @Test fun `nothing pinches a locked film`() = takesNoPinch(PhoneSamples.locked)

    @Test fun `nothing pinches a film waiting to be resumed`() = takesNoPinch(PhoneSamples.resume)

    @Test fun `nothing pinches the picture-in-picture window`() = takesNoPinch(PhoneSamples.pictureInPicture)

    @Test
    fun `nothing pinches a film set to neither Fit nor Fill`() =
        takesNoPinch(film.copy(tuning = TuningUi(fit = PictureFit.Crop239)))

    @Test
    fun `the film becoming a picture-in-picture window lets go of it at once`() {
        show()
        touch {
            fingers(apart = .3f)
            goTo(.36f, from = .3f)
        }

        state = PhoneSamples.pictureInPicture
        compose.waitForIdle()

        assertEquals(false, live.zoom.isHeld)
        assertTrue("${recorder.calls}", recorder.calls.none { it.startsWith("fit(") })
    }

    private fun takesNoPinch(shown: PlayerUiState) {
        show(shown)
        val before = wide()

        pinchOut()

        assertEquals(before, wide(), 0f)
        assertEquals("held by nothing", false, live.zoom.isHeld)
        assertTrue("${recorder.calls}", recorder.calls.none { it.startsWith("fit(") || it.startsWith("level(") })
    }

    private fun pinchOut() {
        touch {
            fingers(apart = .2f)
            goTo(.5f, from = .2f)
            lift()
        }
        compose.waitForIdle()
    }

    private companion object {
        const val HALF = .5f
        const val DELTA = .003f

        /** A 16:9 film on the 873 x 393 dp screen: 698.7 dp wide in Fit, all of the width in Fill. */
        const val FIT = 698.7f / 873f
        const val FILL = 1f
        const val STEPS = 10
        const val FRAME = 16L
        const val SLOWLY = 800L

        /** Fingers rest before they lift, so nothing of their speed is left. */
        const val REST = 300L
        const val DOUBLE_TAP_GAP = 100L
        const val DOUBLE_TAP_WAIT = 400L
    }
}
