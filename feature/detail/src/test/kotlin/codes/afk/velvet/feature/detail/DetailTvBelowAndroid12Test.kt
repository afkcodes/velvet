package codes.afk.velvet.feature.detail

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.Pixels
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.testing.pixels
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * A title's page on a TV below Android 12 (the Sony Bravia and Fire OS are Android 9 to 11): no blur anywhere, so the
 * shades over the art are all that keeps the words and the buttons readable, and all that blends the art into the page.
 */
@Config(sdk = [28])
class DetailTvBelowAndroid12Test : TvScreenshotTest() {
    private val actions = RecordingDetailActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: DetailUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { DetailTvScreen(state, actions) } }
        compose.mainClock.advanceTimeBy(SETTLED_MILLIS)
        compose.waitForIdle()
    }

    /** The movie over a backdrop of pure white, the lightest picture a title can have. */
    private val overWhite: DetailUiState.Loaded
        get() = DetailSamples.movie.copy(title = DetailSamples.movie.title.copy(art = WHITE_ART))

    private fun Dp.px(): Int = (value * DENSITY).toInt()

    @Test
    fun theArtFadesIntoThePageFromItsLeftEdgeAndAtItsFoot() {
        show(overWhite)
        val screen = pixels()
        // Above the words, across the art's left edge: no step from the page into the picture.
        val y = ABOVE_THE_WORDS.px()
        val step = abs(screen.brightness(ART_LEFT.px() + 2, y) - screen.brightness(ART_LEFT.px() - 2, y))
        assertTrue("the art's left edge steps by $step", step < EDGE_STEP)
        // At its foot, right of the posters under it, where only the art and the page meet.
        val foot = screen.color(FOOT_X.px(), ART_FOOT.px() - 2)
        assertTrue("the art's foot is $foot", foot.isNear(VelvetColors.page))
    }

    @Test
    fun overAWhitePictureTheWordsHaveTheirShadeToTheirLastColumn() {
        show(overWhite)
        // The words' column ends 448 dp in; its last pixel over the art, above the kicker, is what their quietest line
        // (the story, the by-line) stands on there.
        val under = pixels().color((WORDS_RIGHT - 1.dp).px(), ABOVE_THE_WORDS.px())
        val ratio = contrast(VelvetColors.fg2, under)
        assertTrue("secondary words over $under are $ratio:1", ratio >= BODY)
    }

    @Test
    fun overAWhitePictureTheCircleButtonsBesidePlayStillShowTheirGlyphs() {
        show(overWhite)
        val screen = pixels()
        for (tag in listOf("btn:list", "btn:more")) {
            val ratio = contrast(VelvetColors.fg, screen.fillOf(tag))
            assertTrue("$tag's glyph is $ratio:1 on its fill", ratio >= LARGE)
        }
    }

    @Test
    fun movieScreenshot() {
        show(DetailSamples.movie)
        capture("tv-title-movie-api28")
    }

    @Test
    fun overAWhitePictureScreenshot() {
        show(overWhite)
        capture("tv-title-white-api28")
    }

    /** The button's own fill, inside its circle and left of its glyph, at its middle. */
    private fun Pixels.fillOf(tag: String): Color {
        val bounds = compose.onNodeWithTag(tag).getBoundsInRoot()
        return color((bounds.left + FILL_INSET).px(), ((bounds.top + bounds.bottom) / 2).px())
    }

    private fun Color.isNear(other: Color): Boolean =
        abs(red - other.red) <= NEAR && abs(green - other.green) <= NEAR && abs(blue - other.blue) <= NEAR

    /** WCAG 2 contrast of [ink] (which may be translucent) over [surface]. */
    private fun contrast(ink: Color, surface: Color): Float {
        val a = ink.compositeOver(surface).luminance()
        val b = surface.luminance()
        return (maxOf(a, b) + LUMINANCE_FLARE) / (minOf(a, b) + LUMINANCE_FLARE)
    }

    private companion object {
        const val SETTLED_MILLIS = 1_500L
        const val DENSITY = 2f
        const val WHITE_ART = "https://img.example.net/hero-white.jpg"

        // The TV Title mock's art is 760 by 470 at the top right of 960 by 540; its words 48 in, 52 down, 400 wide.
        val ART_LEFT = 200.dp
        val ART_FOOT = 470.dp
        val FOOT_X = 900.dp
        val WORDS_RIGHT = 448.dp
        val ABOVE_THE_WORDS = 30.dp
        val FILL_INSET = 6.dp

        const val EDGE_STEP = .02f
        const val NEAR = .02f
        const val BODY = 4.5f
        const val LARGE = 3f
        const val LUMINANCE_FLARE = .05f
    }
}
