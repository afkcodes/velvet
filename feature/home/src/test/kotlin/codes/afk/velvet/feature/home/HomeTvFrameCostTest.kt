package codes.afk.velvet.feature.home

import android.view.View
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.FrameCost
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.frameCost
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of Home on TV asks of the GPU of a television below Android 12 (no blur), at 1920 x 1080: Home was bound
 * by how fast that GPU fills pixels, so these are the pixels it fills. One frame is about one full screen of backdrop,
 * one pass of the shades over the shaded part of the screen, and the rows and words; while the backdrop changes, the
 * next picture over it. No buffer as large as the screen is made, at rest or while the backdrop fades.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class HomeTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View
    private var state by mutableStateOf(HomeSamples.full)

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show() {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) {
                HomeTvScreen(
                    state,
                    persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series),
                    RecordingActions(),
                    {},
                    null,
                )
            }
        }
        compose.waitForIdle()
    }

    private fun frame(): FrameCost = compose.runOnUiThread { view.frameCost() }

    @Test
    fun homeAtRestPaintsTheScreenAboutThreeTimesAndMakesNoBuffer() {
        show()
        val cost = frame()
        println("Home at rest: $cost")
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
        assertEquals("$cost", 1, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.layers)
    }

    @Test
    fun browsingTheRowsPaintsNoMoreThanHomeAtRest() {
        show()
        repeat(2) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            compose.waitForIdle()
        }
        val cost = frame()
        println("Home, browsing the rows: $cost")
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
        assertEquals("$cost", 1, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.fullScreenLayers)
    }

    @Test
    fun theBackdropFadesWithTwoPicturesAndNoBufferAsLargeAsTheScreen() {
        show()
        compose.mainClock.autoAdvance = false
        state = HomeSamples.full.copy(hero = HomeSamples.full.heroes[2])
        val costs =
            List(FADE_FRAMES) {
                compose.mainClock.advanceTimeByFrame()
                frame()
            }
        compose.mainClock.autoAdvance = true
        costs.forEachIndexed { index, cost -> println("Backdrop fade, frame ${index + 1}: $cost") }
        val worst = costs.maxBy { it.screens }
        assertTrue("$worst", worst.screens <= FADING_SCREENS)
        assertTrue("$costs", costs.all { it.fullScreenDraws <= 2 })
        assertTrue("$costs", costs.all { it.fullScreenLayers == 0 })
    }

    /** Focus racing along a row: a new title every few frames, faster than a backdrop can fade in. */
    @Test
    fun browsingFastNeverDrawsMoreThanTwoBackdrops() {
        show()
        compose.mainClock.autoAdvance = false
        val costs =
            (1..FAST_TITLES).flatMap { n ->
                val hero = HomeSamples.full.heroes[2]
                state = HomeSamples.full.copy(hero = hero.copy(key = "fast:$n", backdrop = "$ART/hero-fast-$n.jpg"))
                List(FRAMES_PER_TITLE) {
                    compose.mainClock.advanceTimeByFrame()
                    frame()
                }
            }
        compose.mainClock.autoAdvance = true
        assertTrue("$costs", costs.all { it.fullScreenDraws <= 2 && it.fullScreenLayers == 0 })
        assertTrue("$costs", costs.maxOf { it.screens } <= FADING_SCREENS)
    }

    private companion object {
        const val ART = "https://img.example.net"
        const val FAST_TITLES = 6
        const val FRAMES_PER_TITLE = 4

        /** A whole screen of backdrop, the shades' pass, and the rows and words over them. */
        const val AT_REST_SCREENS = 3.2f

        /** The same with the next picture coming in over the backdrop. */
        const val FADING_SCREENS = 4.2f

        /** The frames of the backdrop's fade, 16 ms each. */
        const val FADE_FRAMES = VelvetMotion.ArtMillis / 16
    }
}
