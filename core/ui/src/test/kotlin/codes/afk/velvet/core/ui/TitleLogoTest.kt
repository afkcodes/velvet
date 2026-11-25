package codes.afk.velvet.core.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import org.junit.Before
import org.junit.Test

private const val NAME = "Tears of Steel"
private const val LOGO = "https://img.example.net/light-logo.png"

/** As metahub answers many films' logos: a 307 to a 404. */
private const val MISSING_LOGO = "https://img.example.net/missing-logo.png"
private const val TAG = "logo"

/**
 * A title's logo on the phone's heroes and on TV: the logo when it loads, the title's name when it has none or fails.
 */
class TitleLogoTest : ScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { content() } }
        compose.waitForIdle()
    }

    @Composable
    private fun Name() {
        BasicText(NAME)
    }

    @Composable
    private fun Hero(url: String?) {
        HeroLogo(url, false, NAME, 240.dp, 84.dp, name = { Name() }, modifier = Modifier.testTag(TAG))
    }

    @Composable
    private fun Tv(url: String?) {
        LogoImage(url, false, NAME, 300.dp, 90.dp, name = { Name() }, modifier = Modifier.testTag(TAG))
    }

    @Test
    fun aHeroLogoThatLoadsIsTheLogoAndNotTheName() {
        show { Hero(LOGO) }
        compose.onNodeWithContentDescription(NAME).assertIsDisplayed()
        compose.onNodeWithText(NAME).assertDoesNotExist()
        // 4:1 fits the 240 width: 240 x 60.
        compose.onNodeWithTag(TAG).assertWidthIsEqualTo(240.dp).assertHeightIsEqualTo(60.dp)
    }

    @Test
    fun aHeroLogoThatCannotBeLoadedGivesWayToTheName() {
        show { Hero(MISSING_LOGO) }
        compose.onNodeWithText(NAME).assertIsDisplayed()
        compose.onNodeWithContentDescription(NAME).assertDoesNotExist()
    }

    @Test
    fun aHeroWithNoLogoShowsTheName() {
        show { Hero(null) }
        compose.onNodeWithText(NAME).assertIsDisplayed()
    }

    @Test
    fun aTvLogoThatLoadsIsTheLogoInItsWholeBox() {
        show { Tv(LOGO) }
        compose.onNodeWithContentDescription(NAME).assertIsDisplayed()
        compose.onNodeWithText(NAME).assertDoesNotExist()
        compose.onNodeWithTag(TAG).assertWidthIsEqualTo(300.dp).assertHeightIsEqualTo(90.dp)
    }

    @Test
    fun aTvLogoThatCannotBeLoadedGivesWayToTheName() {
        show { Tv(MISSING_LOGO) }
        compose.onNodeWithText(NAME).assertIsDisplayed()
        compose.onNodeWithContentDescription(NAME).assertDoesNotExist()
    }

    @Test
    fun aTvTitleWithNoLogoShowsTheName() {
        show { Tv(null) }
        compose.onNodeWithText(NAME).assertIsDisplayed()
    }
}
