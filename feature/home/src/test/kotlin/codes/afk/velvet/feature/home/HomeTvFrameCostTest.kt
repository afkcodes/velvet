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
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.FrameCost
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.frameCost
import codes.afk.velvet.core.testing.installFakeArtworkTelling
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of Home on TV asks of the GPU of a television below Android 12, at 1920 x 1080: these are the pixels it
 * fills, the window's own included. At rest the stage (960 x 440 dp of the 960 x 540 screen, its picture and shades
 * baked into one opaque bitmap) is painted once and the rows and words over it; while the stage changes, the next one
 * over it. The window's background and the page's paper are no pass (clears), and no buffer as large as the screen is
 * made. A stage is baked once for a title, and found again when focus comes back to it.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class HomeTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View
    private var state by mutableStateOf(HomeSamples.full)

    /** The stages read to be baked (read in software, which only a bake, a logo and a light do), in order. */
    private val bakeReads = CopyOnWriteArrayList<String>()

    @Before
    fun fakeArtwork() {
        installFakeArtworkTelling(ApplicationProvider.getApplicationContext()) { asked ->
            if (asked.software) bakeReads += asked.url
        }
    }

    private fun show(paper: Paper = Paper.Ink) {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv, paper = paper) {
                HomeTvScreen(
                    state,
                    persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series),
                    RecordingActions(),
                    {},
                    null,
                    baker = BakedHere,
                )
            }
        }
        compose.waitForIdle()
    }

    /** The whole window's frame: its background and Home over it. */
    private fun frame(): FrameCost = compose.runOnUiThread { view.rootView.frameCost() }

    private fun focusOn(n: Int) {
        val hero = HomeSamples.full.heroes[2]
        state = HomeSamples.full.copy(hero = hero.copy(key = "title:$n", backdrop = "$ART/hero-$n.jpg"))
    }

    private fun framesFor(millis: Long): List<FrameCost> =
        List((millis / FRAME_MILLIS).toInt()) {
            compose.mainClock.advanceTimeByFrame()
            frame()
        }

    @Test
    fun homeAtRestPaintsItsStageOnceAndNoBuffer() {
        show()
        val cost = frame()
        println("Home at rest: $cost")
        assertEquals("the stage is no full-screen draw: it is the screen's top 440 dp", 0, cost.fullScreenDraws)
        assertEquals("the window's background and the page's paper are clears: $cost", 2, cost.clears)
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
        assertEquals("$cost", 0, cost.layers)
    }

    @Test
    fun onPaperTheStageIsShorterAndTheRowsStandOnTheClear() {
        show(Paper.Paper)
        val cost = frame()
        println("Home at rest on Paper: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= PAPER_SCREENS)
        assertEquals("$cost", 0, cost.layers)
    }

    @Test
    fun browsingTheRowsMakesNoBufferAsLargeAsTheScreen() {
        show()
        repeat(2) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            compose.waitForIdle()
        }
        val cost = frame()
        println("Home, browsing the rows: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= BROWSING_SCREENS)
        assertEquals("$cost", 0, cost.fullScreenLayers)
    }

    @Test
    fun aNewStageFadesInOverTheOldWithNoBufferAsLargeAsTheScreen() {
        show()
        compose.mainClock.autoAdvance = false
        focusOn(1)
        val costs = framesFor(VelvetMotion.ArtMillis + SETTLE_MILLIS)
        compose.mainClock.autoAdvance = true
        costs.forEachIndexed { index, cost -> println("New title, frame ${index + 1}: $cost") }
        assertTrue("$costs", costs.all { it.fullScreenDraws == 0 && it.fullScreenLayers == 0 })
        assertTrue("a fade was drawn: $costs", costs.any { it.screens > costs.last().screens + STAGE_SHARE / 2 })
        assertTrue("$costs", costs.maxOf { it.screens } <= FADING_SCREENS)
        assertEquals(listOf(1), titlesBaked())
    }

    /** The numbered titles whose stages were read to be baked, in order. */
    private fun titlesBaked(): List<Int> = bakeReads.mapNotNull {
        it.substringAfterLast("/hero-", "").removeSuffix(".jpg").toIntOrNull()
    }

    @Test
    fun aTitleComeBackToFindsItsStageBaked() {
        show()
        compose.mainClock.autoAdvance = false
        focusOn(REVISITED)
        framesFor(VelvetMotion.ArtMillis + SETTLE_MILLIS)
        focusOn(REVISITED + 1)
        framesFor(VelvetMotion.ArtMillis + SETTLE_MILLIS)
        focusOn(REVISITED)
        framesFor(VelvetMotion.ArtMillis + SETTLE_MILLIS)
        compose.mainClock.autoAdvance = true
        assertEquals("each baked once", listOf(REVISITED, REVISITED + 1), titlesBaked())
    }

    private companion object {
        const val ART = "https://img.example.net"
        const val FRAME_MILLIS = 16L
        const val SETTLE_MILLIS = 200L

        /** The stage's share of the screen: 440 of 540 dp. */
        const val STAGE_SHARE = 440f / 540f

        /**
         * The stage once (.81 of the screen), and the rows and words over it: each card's picture once, its ground and
         * hairline in it, and nothing of the row past the screen's foot (1.09 measured).
         */
        const val AT_REST_SCREENS = 1.15f

        /** The same, with the focused card's light around it (1.23 measured). */
        const val BROWSING_SCREENS = 1.3f

        /** On Paper the stage is 300 of 540 dp, and the tiles stand on their shadows (1.01 measured). */
        const val PAPER_SCREENS = 1.05f

        /** The same with the next stage coming in over it (1.91 measured). */
        const val FADING_SCREENS = 2.0f

        const val REVISITED = 200
    }
}
