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
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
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
 * A title's page on a TV below Android 12 (the Sony Bravia and Fire OS are Android 9 to 11), the TV series mock's: no
 * blur anywhere, so the shades baked into the art are all that keeps the words and the buttons readable, and all that
 * blends the art into the page.
 */
@Config(sdk = [28])
class DetailTvBelowAndroid12Test : TvScreenshotTest() {
    private val actions = RecordingDetailActions()
    private val ink = VelvetColorScheme.Default

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: DetailUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) {
                DetailTvScreen(state, actions, baker = BakedHere, tint = SeriesTint)
            }
        }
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
        assertTrue("the art's foot is $foot", foot.isNear(ink.bg))
    }

    @Test
    fun overAWhitePictureTheStoryHasItsShadeToItsLastColumn() {
        show(overWhite)
        // The story's lines end 488 dp in (48 in, at most 440 wide); its last pixel there, on its first line, is what
        // its quietest words stand on.
        val under = pixels().color((STORY_RIGHT - 1.dp).px(), STORY_LINE.px())
        val ratio = contrast(ink.onScrim.copy(alpha = SOFT), under)
        assertTrue("the story's words over $under are $ratio:1", ratio >= BODY)
    }

    @Test
    fun overAWhitePictureTheCircleButtonsBesidePlayStillShowTheirGlyphs() {
        show(overWhite)
        val screen = pixels()
        for (tag in listOf("btn:list", "btn:more")) {
            val ratio = contrast(ink.onScrim, screen.fillOf(tag))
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

        // The TV series mock's art is 740 by 416 at the top right of 960 by 540; the story 48 in, at most 440 wide, its
        // first line about 166 dp down under the eyebrow, the logo and the facts.
        val ART_LEFT = 220.dp
        val ART_FOOT = 416.dp
        val FOOT_X = 900.dp
        val STORY_RIGHT = 488.dp
        val STORY_LINE = 166.dp
        val ABOVE_THE_WORDS = 30.dp
        val FILL_INSET = 6.dp

        /** The words over the picture that are quieter: the words' ink at 80 % (`.on-art .soft`). */
        const val SOFT = .8f
        const val EDGE_STEP = .02f
        const val NEAR = .02f
        const val BODY = 4.5f
        const val LARGE = 3f
        const val LUMINANCE_FLARE = .05f
    }
}
