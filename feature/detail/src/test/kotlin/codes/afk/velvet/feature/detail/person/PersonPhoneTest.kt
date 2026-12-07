package codes.afk.velvet.feature.detail.person

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PocoScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.PhoneTabBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.detail.person.preview.PersonSamples
import codes.afk.velvet.feature.detail.person.ui.phone.PersonPhoneScreen
import codes.afk.velvet.feature.detail.person.ui.phone.PosterOrigins
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** A person's page on the phone, in the app's frame, under the tab bar. */
class PersonPhoneTest : PocoScreenshotTest() {
    private val actions = RecordingPersonActions()

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: PersonUiState) = showOnPoco {
        VelvetTheme(FormFactor.Phone) {
            val pages = rememberBackdrop()
            Box(Modifier.fillMaxSize()) {
                PersonPhoneScreen(state, actions, remember { PosterOrigins() }, Modifier.backdropSource(pages))
                PhoneTabBar(
                    persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library),
                    TopDestination.Home,
                    {},
                    Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }

    @Test
    fun loaded() {
        show(PersonSamples.loaded)
        captureWindow("phone-person")
    }

    @Test
    fun loading() {
        show(PersonSamples.loading)
        captureWindow("phone-person-loading")
    }

    @Test
    fun failed() {
        show(PersonSamples.failed)
        captureWindow("phone-person-failed")
        compose.onNodeWithTag("btn:retry").performClick()
        assertEquals(listOf("retry"), actions.calls)
    }

    @Test
    fun refused() {
        show(PersonSamples.refused)
        compose
            .onNodeWithText("TMDB does not accept your token. Check it in Settings, under Cast and crew.")
            .assertIsDisplayed()
    }

    @Test
    fun nothingKnown() {
        show(PersonSamples.bare)
        captureWindow("phone-person-bare")
    }

    @Test
    @Config(qualifiers = "w393dp-h873dp-440dpi", fontScale = 2f)
    fun atLargeType() {
        show(PersonSamples.loaded)
        captureWindow("phone-person-large-type")
    }

    @Test
    fun aTitleBeingOpenedShowsTheSpinner() {
        val titles = (PersonSamples.loaded.content as PersonContent.Loaded).titles
        show(PersonSamples.loaded.copy(opening = titles.first()))
        compose.onNodeWithTag("poster:busy", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun aTapOnAPosterOpensItAndBackLeaves() {
        show(PersonSamples.loaded)
        compose.onNodeWithTag("person:grid").performScrollToNode(hasTestTag("person:title:series:2"))
        compose.onNodeWithTag("person:title:series:2").performClick()
        compose.onNodeWithTag("person:top").assertIsDisplayed()
        assertEquals(listOf("open series:2"), actions.calls)
    }

    @Test
    fun moreOpensTheWholeBiography() {
        show(PersonSamples.loaded)
        compose.onNodeWithTag("btn:read").performClick()
        compose.onNodeWithText("Less", substring = true).assertIsDisplayed()
    }

    @Test
    fun aTitleThatDidNotOpenSaysWhy() {
        show(PersonSamples.loaded.copy(problem = PersonProblem.NotOnImdb))
        compose.onNodeWithTag("person:problem").assertIsDisplayed()
        captureWindow("phone-person-problem")
    }
}
