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
import codes.afk.velvet.core.testing.installFakeArtworkTelling
import codes.afk.velvet.core.ui.BackdropBaker
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of Home on TV asks of the GPU of a television below Android 12, at 1920 x 1080: Home was bound by how
 * fast that GPU fills pixels, so these are the pixels it fills, the window's own included. At rest the screen is
 * painted once whole (the backdrop, its shades baked in) and the rows and words over it; while the backdrop changes,
 * the next picture over it. The window's background is no pass (the frame's clear), and no buffer as large as the
 * screen is made. A backdrop is baked only for a title focus rests on, and once.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class HomeTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View
    private var state by mutableStateOf(HomeSamples.full)

    /** The backdrops read to be baked (read in software, which only a bake does), in order. */
    private val bakeReads = CopyOnWriteArrayList<String>()

    @Before
    fun fakeArtwork() {
        installFakeArtworkTelling(ApplicationProvider.getApplicationContext()) { asked ->
            if (asked.software) bakeReads += asked.url
        }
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
                    backdropBaker = BackdropBaker(Dispatchers.Unconfined),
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
    fun homeAtRestPaintsTheScreenOnceWhole() {
        show()
        val cost = frame()
        println("Home at rest: $cost")
        assertEquals("$cost", 1, cost.fullScreenDraws)
        assertEquals("the window's background is the frame's clear: $cost", 1, cost.clears)
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
        assertEquals("$cost", 0, cost.layers)
    }

    @Test
    fun browsingTheRowsPaintsTheScreenOnceWhole() {
        show()
        repeat(2) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            compose.waitForIdle()
        }
        val cost = frame()
        println("Home, browsing the rows: $cost")
        assertEquals("$cost", 1, cost.fullScreenDraws)
        assertTrue("$cost", cost.screens <= BROWSING_SCREENS)
        assertEquals("$cost", 0, cost.fullScreenLayers)
    }

    @Test
    fun theBackdropFadesWithTwoPicturesAndNoBufferAsLargeAsTheScreen() {
        show()
        compose.mainClock.autoAdvance = false
        focusOn(1)
        val costs = framesFor(FOCUS_REST_MILLIS + VelvetMotion.ArtMillis + SETTLE_MILLIS)
        compose.mainClock.autoAdvance = true
        costs.forEachIndexed { index, cost -> println("New title, frame ${index + 1}: $cost") }
        assertTrue("$costs", costs.all { it.fullScreenDraws <= 2 && it.fullScreenLayers == 0 })
        assertTrue("a fade was drawn: $costs", costs.any { it.fullScreenDraws == 2 })
        assertEquals("and has ended: $costs", 1, costs.last().fullScreenDraws)
        assertTrue("$costs", costs.maxOf { it.screens } <= FADING_SCREENS)
        assertEquals(listOf(1), titlesBaked())
    }

    /** Focus racing along a row: a new title every few frames, faster than focus rests on any. */
    @Test
    fun browsingFastBakesOnlyTheTitleFocusRestsOn() {
        show()
        compose.mainClock.autoAdvance = false
        val costs =
            (1..FAST_TITLES).flatMap { n ->
                focusOn(FAST_FIRST + n)
                framesFor(FRAMES_PER_TITLE * FRAME_MILLIS)
            } + framesFor(FOCUS_REST_MILLIS + VelvetMotion.ArtMillis + SETTLE_MILLIS)
        compose.mainClock.autoAdvance = true
        assertTrue("$costs", costs.all { it.fullScreenDraws <= 2 && it.fullScreenLayers == 0 })
        assertEquals("only the last title, where focus rested", listOf(FAST_FIRST + FAST_TITLES), titlesBaked())
    }

    /** The numbered titles whose backdrops were read to be baked, in order. */
    private fun titlesBaked(): List<Int> = bakeReads.mapNotNull {
        it.substringAfterLast("/hero-", "").removeSuffix(".jpg").toIntOrNull()
    }

    @Test
    fun aTitleComeBackToFindsItsBackdropBaked() {
        show()
        compose.mainClock.autoAdvance = false
        focusOn(REVISITED)
        framesFor(FOCUS_REST_MILLIS + VelvetMotion.ArtMillis + SETTLE_MILLIS)
        focusOn(REVISITED + 1)
        framesFor(FOCUS_REST_MILLIS + VelvetMotion.ArtMillis + SETTLE_MILLIS)
        focusOn(REVISITED)
        // Baked already: it comes in at once, without waiting for focus to rest.
        val back = framesFor(FOCUS_REST_MILLIS)
        compose.mainClock.autoAdvance = true
        assertTrue("it comes in before focus would have rested: $back", back.any { it.fullScreenDraws == 2 })
        assertEquals("each baked once", listOf(REVISITED, REVISITED + 1), titlesBaked())
    }

    private companion object {
        const val ART = "https://img.example.net"
        const val FRAME_MILLIS = 16L
        const val SETTLE_MILLIS = 200L

        /** A whole screen of backdrop, and the rows and words over it. */
        const val AT_REST_SCREENS = 1.5f
        const val BROWSING_SCREENS = 1.8f

        /** The same with the next picture coming in over the backdrop. */
        const val FADING_SCREENS = 2.8f

        const val FAST_FIRST = 100
        const val FAST_TITLES = 10
        const val FRAMES_PER_TITLE = 4L
        const val REVISITED = 200
    }
}
