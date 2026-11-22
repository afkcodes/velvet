package codes.afk.velvet.feature.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.PhoneBottomBar
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test

/** Every state of Home on the phone (412 x 915 dp), in the app's frame: the screen over the bottom navigation. */
class HomePhoneScreenshotTest : PhoneScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: HomeUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) { HomePhoneScreen(state, RecordingActions()) }
                    PhoneBottomBar(
                        persistentListOf(
                            TopDestination.Home,
                            TopDestination.Search,
                            TopDestination.Library,
                            TopDestination.Settings,
                        ),
                        TopDestination.Home,
                        {},
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun loading() {
        show(HomeSamples.loading)
        capture("phone-home-loading")
    }

    @Test
    fun fullWithTitleHero() {
        show(HomeSamples.fullWithTitleHero)
        capture("phone-home-full")
    }

    @Test
    fun scrolledUnderTheStatusBar() {
        show(HomeSamples.fullWithTitleHero)
        compose.onNodeWithTag("home:list").performScrollToIndex(2)
        compose.waitForIdle()
        capture("phone-home-scrolled")
    }

    @Test
    fun fullResumingAnEpisode() {
        show(HomeSamples.full)
        capture("phone-home-resume-hero")
    }

    @Test
    fun partialFailure() {
        show(HomeSamples.partialFailure)
        capture("phone-home-partial-failure")
    }

    @Test
    fun emptyBecauseNothingAnswered() {
        show(HomeSamples.empty)
        capture("phone-home-empty")
    }

    @Test
    fun noAddons() {
        show(HomeSamples.noAddons)
        capture("phone-home-no-addons")
    }
}
