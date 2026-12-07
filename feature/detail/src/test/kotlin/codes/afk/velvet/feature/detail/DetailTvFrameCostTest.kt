package codes.afk.velvet.feature.detail

import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.FrameCost
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.frameCost
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * What a frame of a title's page on TV asks of the GPU of a television below Android 12 (the Sony), at 1920 x 1080: the
 * picture and its shades are one baked picture drawn once, over nothing but the frame's clear, and no buffer is made,
 * at rest, with focus on Resume, or with the sources' panel over the page.
 */
@Config(sdk = [28])
class DetailTvFrameCostTest : TvScreenshotTest() {
    private lateinit var view: View

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(openSources: Boolean = false) {
        compose.setContent {
            view = LocalView.current
            VelvetTheme(FormFactor.Tv) {
                DetailTvScreen(
                    DetailSamples.series,
                    RecordingDetailActions(),
                    openSources = openSources,
                    baker = BakedHere,
                    tint = SeriesTint,
                )
            }
        }
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    /** The whole window's frame: its background and the page over it. */
    private fun frame(): FrameCost = compose.runOnUiThread { view.rootView.frameCost() }

    @Test
    fun thePageAtRestPaintsThePictureOnceOverTheClearAndNoLargeBuffer() {
        show()
        val cost = frame()
        println("The title page at rest: $cost")
        assertEquals(
            "no draw covers the screen: the page's ground is the frame's clear: $cost",
            0,
            cost.fullScreenDraws,
        )
        assertEquals("$cost", 0, cost.fullScreenLayers)
        // Only the buttons' glyphs, which cross-fade to white as focus comes: glyph-sized and drawn straight onto the
        // screen (`CompositingStrategy.ModulateAlpha`), which a software canvas counts as buffers and a device does
        // not.
        assertTrue("$cost", cost.layers <= GLYPH_LAYERS)
        assertTrue("$cost", cost.screens <= AT_REST_SCREENS)
    }

    @Test
    fun theSourcesPanelOverThePageMakesNoBufferAsLargeAsTheScreen() {
        show(openSources = true)
        val cost = frame()
        println("The title page under its sources: $cost")
        assertEquals("the dim is the one draw over the whole screen: $cost", 1, cost.fullScreenDraws)
        assertEquals("$cost", 0, cost.fullScreenLayers)
        assertTrue("$cost", cost.screens <= PANEL_SCREENS)
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L

        /**
         * The baked picture (740 x 416 of 960 x 540: 0.59 of the screen), the episodes' stills and the buttons: under
         * one and a half screens.
         */
        const val AT_REST_SCREENS = 1.5f

        /** The page under it, the dim over the whole screen and the panel (430 of 960 wide) with its rows. */
        const val PANEL_SCREENS = 3.2f

        /** Two glyphs each for Sources, Play and "⋯" (My List's is solid, and does not cross-fade). */
        const val GLYPH_LAYERS = 6
    }
}
