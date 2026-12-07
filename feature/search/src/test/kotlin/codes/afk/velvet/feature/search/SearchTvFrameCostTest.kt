package codes.afk.velvet.feature.search

import android.view.View
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.FrameCost
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.frameCost
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.search.ui.tv.SearchTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of Search on TV asks of the GPU of a television below Android 12, at 1920 x 1080: the paper is the
 * frame's clear, and over it only the keys, the field and the posters are painted; nothing is drawn through a buffer,
 * whether the results rest or focus moves through the letters.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class SearchTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show() {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) {
                SearchTvScreen(
                    SearchSamples.foundWithSeries,
                    persistentListOf(TopDestination.Home, TopDestination.Search),
                    RecordingActions(),
                    {},
                )
            }
        }
        compose.waitForIdle()
    }

    private fun frame(): FrameCost = compose.runOnUiThread { view.rootView.frameCost() }

    @Test
    fun searchAtRestPaintsNoWholeScreenOverItsPaper() {
        show()
        val cost = frame()
        println("Search at rest: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.layers)
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
    }

    @Test
    fun movingThroughTheLettersPaintsNoMore() {
        show()
        repeat(3) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            compose.waitForIdle()
        }
        val cost = frame()
        println("Search, moving through the letters: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.layers)
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
    }

    private companion object {
        /** The posters, the keys and the field over the paper: well under the screen once. */
        const val AT_REST_SCREENS = 0.6f
    }
}
