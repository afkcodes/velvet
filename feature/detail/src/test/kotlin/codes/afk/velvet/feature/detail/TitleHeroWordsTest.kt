package codes.afk.velvet.feature.detail

import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.detail.preview.DetailSamples
import codes.afk.velvet.feature.detail.ui.phone.TitleHero
import codes.afk.velvet.feature.detail.ui.phone.WordsTop
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** Where the phone title page's words stand, which the hero's blur is anchored to (`--bt`, 27 dp above them). */
@Config(qualifiers = "w393dp-h873dp-440dpi")
class TitleHeroWordsTest : ScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    /** The blur's top, once the words of [page]'s hero are laid out and settled, and where the words then begin. */
    private fun anchor(page: DetailUiState.Loaded): Pair<Dp?, Dp> {
        val words = WordsTop()
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                TitleHero(page, RecordingDetailActions(), rememberBackdrop(), words, onSources = {})
            }
        }
        compose.waitForIdle()
        return words.blurTop() to compose.onNodeWithTag("detail:words").getBoundsInRoot().top
    }

    @Test
    fun aLogoThatCannotBeLoadedSettlesTheWordsAndTheBlurStandsOverTheNameInItsPlace() {
        val (blurTop, wordsTop) = anchor(DetailSamples.missingLogo)
        compose.onNode(hasText("The Long Shore") and hasAnyAncestor(hasTestTag("detail:words"))).assertExists()
        val top = checkNotNull(blurTop) { "the words are settled" }
        assertEquals(wordsTop.value - BLUR_ABOVE_WORDS, top.value, TOLERANCE)
    }

    @Test
    fun aLogoThatLoadsAnchorsTheBlurOverTheWordsAsTheyStand() {
        val (blurTop, wordsTop) = anchor(DetailSamples.movie)
        assertEquals(wordsTop.value - BLUR_ABOVE_WORDS, checkNotNull(blurTop).value, TOLERANCE)
    }

    private companion object {
        const val BLUR_ABOVE_WORDS = 27f
        const val TOLERANCE = 0.5f
    }
}
