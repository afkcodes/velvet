package codes.afk.velvet.feature.library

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
import codes.afk.velvet.feature.library.ui.tv.LibraryTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of the Library on TV asks of the GPU of a television below Android 12, at 1920 x 1080: the paper is the
 * frame's clear, and over it only the bar and the posters are painted; nothing is drawn through a buffer, whether the
 * grid rests or focus moves along it.
 */
@OptIn(ExperimentalTestApi::class)
@Config(sdk = [28])
class LibraryTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show() {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) {
                LibraryTvScreen(
                    LibrarySamples.watchlistFull,
                    persistentListOf(TopDestination.Home, TopDestination.Library),
                    RecordingActions(),
                    {},
                )
            }
        }
        compose.waitForIdle()
    }

    private fun frame(): FrameCost = compose.runOnUiThread { view.rootView.frameCost() }

    @Test
    fun libraryAtRestPaintsNoWholeScreenOverItsPaper() {
        show()
        val cost = frame()
        println("Library at rest: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.layers)
        assertTrue("$cost", cost.screens <= SCREENS)
    }

    @Test
    fun movingAlongTheGridPaintsNoMore() {
        show()
        repeat(2) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            compose.waitForIdle()
        }
        val cost = frame()
        println("Library, moving along the grid: $cost")
        assertEquals("$cost", 0, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.layers)
        assertTrue("$cost", cost.screens <= SCREENS)
    }

    private companion object {
        /**
         * Posters cover most of the screen, each its picture once (its ground only until the picture comes), and the
         * focused one's light around it (ADR 0020's one TV focus): under the screen once over (0.74 measured).
         */
        const val SCREENS = 0.8f
    }
}
