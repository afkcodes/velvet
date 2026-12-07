package codes.afk.velvet.feature.player

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.testing.FrameCost
import codes.afk.velvet.core.testing.PhoneLandscapeScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.frameCost
import codes.afk.velvet.feature.player.preview.MockSamples
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of the TV player asks of a television's GPU below Android 12, at 1920 x 1080 (ADR 0020): the film is
 * painted once (here the made-up frame; on a device its own surface, which the window does not paint), and over it only
 * the light scrims' edges and the controls, each carrying its own dark: no blur, no copy of the film, and no buffer as
 * large as the screen. Showing or hiding the controls paints no more than they do at rest, and the position's ticks
 * recompose nothing.
 *
 * Drawn in software every layer at an alpha is counted as a buffer: the buttons' glyphs crossing from one ink to the
 * other (each the size of a glyph) and the controls' fade, which a device draws straight onto the screen
 * (`CompositingStrategy.ModulateAlpha`). So the fade is held to what it paints, and the rest to no buffer at all.
 */
@Config(sdk = [28])
class PlayerTvFrameCostTest : TvScreenshotTest() {
    private val costs = FrameCosts(compose)
    private val live = TickingLive(MockSamples.tvLive())
    private var state by mutableStateOf(MockSamples.tv)

    private fun show() = costs.show { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, live, NoActions) } }

    @Test
    fun withTheControlsUpTheFilmIsPaintedOnceAndLittleOverIt() {
        show()
        val cost = costs.frame()
        println("TV, controls up: $cost")
        assertEquals("$cost", 1, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.fullScreenLayers)
        assertTrue("$cost", cost.screens <= CONTROLS_UP_SCREENS)
    }

    @Test
    fun withTheControlsAwayOnlyTheFilmIsPainted() {
        state = MockSamples.tv.copy(controlsVisible = false)
        show()
        val cost = costs.frame()
        println("TV, controls away: $cost")
        assertEquals("$cost", 1, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.layers)
        assertTrue("$cost", cost.screens <= FILM_ALONE_SCREENS)
    }

    @Test
    fun hidingAndShowingTheControlsPaintsNoMoreThanTheyDoAtRest() {
        show()
        val fading =
            costs.whileChanging(VelvetMotion.FastMillis.toLong()) { state = state.copy(controlsVisible = false) }
        val back = costs.whileChanging(VelvetMotion.FastMillis.toLong()) { state = state.copy(controlsVisible = true) }
        assertTrue("$fading $back", (fading + back).all { it.fullScreenDraws == 1 })
        assertTrue("$fading $back", (fading + back).all { it.screens <= CONTROLS_UP_SCREENS })
        assertEquals("${fading.last()}", 0, fading.last().layers)
        assertEquals("${back.last()}", 0, back.last().fullScreenLayers)
    }

    @Test
    fun thePositionTickingRecomposesNothing() {
        show()
        assertEquals(0, costs.recompositionsWhile { repeat(TICKS) { live.tick(TICK_MS) } })
    }
}

/**
 * The same of the phone player held sideways (`phone-player`, 915 x 412): the film once, and over it the scrims' edges
 * and the controls; nothing blurred, no copy of the film, no buffer at rest; the controls fading paint no more than at
 * rest (their fade is a buffer only in software, as on TV); the position's ticks recompose nothing.
 */
class PlayerPhoneFrameCostTest : PhoneLandscapeScreenshotTest() {
    private val costs = FrameCosts(compose)
    private val live = TickingLive(MockSamples.phoneLive())
    private var state by mutableStateOf(MockSamples.phone)

    private fun show() = costs.show {
        VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, live, NoActions, SampleLevels) }
    }

    @Test
    fun withTheControlsUpTheFilmIsPaintedOnceAndLittleOverIt() {
        show()
        val cost = costs.frame()
        println("Phone, controls up: $cost")
        assertEquals("$cost", 1, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.layers)
        assertTrue("$cost", cost.screens <= PHONE_CONTROLS_UP_SCREENS)
    }

    @Test
    fun hidingAndShowingTheControlsPaintsNoMoreThanTheyDoAtRest() {
        show()
        val fading = costs.whileChanging(FADE_MILLIS) { state = state.copy(controlsVisible = false) }
        val back = costs.whileChanging(FADE_MILLIS) { state = state.copy(controlsVisible = true) }
        assertTrue("$fading $back", (fading + back).all { it.fullScreenDraws == 1 })
        assertTrue("$fading $back", (fading + back).all { it.screens <= PHONE_CONTROLS_UP_SCREENS })
        assertEquals("away, the film alone", 0, fading.last().layers)
        assertEquals("${back.last()}", 0, back.last().layers)
        assertTrue("${fading.last()}", fading.last().screens <= FILM_ALONE_SCREENS)
    }

    @Test
    fun thePositionTickingRecomposesNothing() {
        show()
        assertEquals(0, costs.recompositionsWhile { repeat(TICKS) { live.tick(TICK_MS) } })
    }
}

/** A screen shown in [compose], and what its frames cost. */
private class FrameCosts(private val compose: ComposeContentTestRule) {
    private lateinit var view: View

    fun show(content: @Composable () -> Unit) {
        compose.setContent {
            view = LocalView.current
            content()
        }
        compose.waitForIdle()
    }

    /** The whole window's frame: its background and the player over it. */
    fun frame(): FrameCost = compose.runOnUiThread { view.rootView.frameCost() }

    /** Each frame's cost for [millis] after [change], frame by frame, then the clock runs on its own again. */
    fun whileChanging(millis: Long, change: () -> Unit): List<FrameCost> {
        compose.mainClock.autoAdvance = false
        compose.runOnIdle(change)
        val frames =
            List((millis / FRAME_MILLIS + SETTLE_FRAMES).toInt()) {
                compose.mainClock.advanceTimeByFrame()
                frame()
            }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        return frames
    }

    /** How many times the screen's compositions applied changes while [action] ran. */
    fun recompositionsWhile(action: () -> Unit): Long {
        val before = recompositions()
        compose.runOnIdle(action)
        compose.waitForIdle()
        return recompositions() - before
    }

    private fun recompositions(): Long = Recomposer.runningRecomposers.value.sumOf { it.changeCount }
}

/** The made-up film, whose position the test moves on ([tick]) as the engine would. */
private class TickingLive(private val film: PreviewLive) : PlayerLive by film {
    private val position = MutableStateFlow(film.progress.value)
    override val progress: StateFlow<PlaybackProgress> = position

    fun tick(ms: Long) {
        position.value = position.value.copy(positionMs = position.value.positionMs + ms)
    }
}

private const val FRAME_MILLIS = 16L
private const val SETTLE_FRAMES = 4L

/** Long enough for the phone's controls to come and go on Uta's `Fade`. */
private const val FADE_MILLIS = 600L

/** The film once, the TV's scrims' edges (22 % and 18 % of the screen) and the controls over them. */
private const val CONTROLS_UP_SCREENS = 1.6f

/** The same on the phone, whose scrims reach further (24 % and 20 %) and whose controls are larger on its screen. */
private const val PHONE_CONTROLS_UP_SCREENS = 1.75f

/** The film, and nothing over it. */
private const val FILM_ALONE_SCREENS = 1.05f

/** Two seconds of the position's ticks, each moving the times and the bar within the same figures. */
private const val TICKS = 8
private const val TICK_MS = 250L
