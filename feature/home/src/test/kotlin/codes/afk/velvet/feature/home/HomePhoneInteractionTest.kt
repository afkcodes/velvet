package codes.afk.velvet.feature.home

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Home on the phone, by touch: what a tap does, and that every target is big enough for a thumb. */
class HomePhoneInteractionTest : PhoneScreenshotTest() {
    private val actions = RecordingActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: HomeUiState) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { HomePhoneScreen(state, actions) } }
        compose.waitForIdle()
    }

    @Test
    fun playResumesTheEpisodeTheHeroIsAbout() {
        show(HomeSamples.full)
        compose.onNodeWithTag("home:play").performClick()
        assertEquals(listOf("resume:series:tt300:6:4"), actions.calls)
    }

    @Test
    fun playPlaysATitleFromACatalogAndDetailsOpensIt() {
        show(HomeSamples.fullWithTitleHero)
        compose.onNodeWithTag("home:play").performClick()
        compose.onNodeWithTag("home:details").performClick()
        assertEquals(listOf("play:movie:tt100", "open:movie:tt100"), actions.calls)
    }

    @Test
    fun aTappedCardOpensItsTitleAndAContinueCardResumes() {
        show(HomeSamples.full)
        compose.onNode(hasContentDescription("Harbour Lights") and hasClickAction()).performClick()
        compose.onNode(hasContentDescription("The Night Desk, S2 · E3 · 31 min left")).performClick()
        assertEquals(listOf("open:movie:tt100", "resume:series:tt301:2:3"), actions.calls)
    }

    @Test
    fun theHeroButtonsAreAtLeast48DpTall() {
        show(HomeSamples.fullWithTitleHero)
        compose.onNodeWithTag("home:play").assertHeightIsAtLeast(MIN_TARGET)
        compose.onNodeWithTag("home:details").assertHeightIsAtLeast(MIN_TARGET).assertWidthIsAtLeast(MIN_TARGET)
    }

    @Test
    fun withNoAddOnsThereIsAWayToAddOne() {
        show(HomeSamples.noAddons)
        compose.onNodeWithTag("home:add").assertHeightIsAtLeast(MIN_TARGET).performClick()
        assertEquals(listOf("addAddon"), actions.calls)
    }

    private companion object {
        val MIN_TARGET = 48.dp
    }
}
