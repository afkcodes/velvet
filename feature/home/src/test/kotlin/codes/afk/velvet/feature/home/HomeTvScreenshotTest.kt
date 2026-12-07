package codes.afk.velvet.feature.home

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/** Every state of Home on TV (960 x 540 dp), with made-up artwork and the real focus effects. */
class HomeTvScreenshotTest : TvScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(state: HomeUiState) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) {
                HomeTvScreen(
                    state,
                    persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series),
                    RecordingActions(),
                    {},
                    null,
                    baker = BakedHere,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun loading() {
        show(HomeSamples.loading)
        capture("tv-home-loading")
    }

    @Test
    fun aRowWaitingForItsTitles() {
        show(HomeSamples.waitingRow)
        capture("tv-home-waiting-row")
    }

    @Test
    fun fullWithSomethingToContinue() {
        show(HomeSamples.full)
        capture("tv-home-full")
    }

    /** The same below Android 12, a television like the Sony and Fire OS: the art has no soft focus there. */
    @Test
    @Config(sdk = [28])
    fun fullBelowAndroid12() {
        show(HomeSamples.full)
        capture("tv-home-full-api28")
    }

    /**
     * Down into the posters: the rows stand higher so the focused card shows whole; the plot and buttons step aside.
     */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun browsingTheRows() {
        show(HomeSamples.full)
        repeat(2) {
            compose.onRoot().performKeyInput { pressKey(Key.DirectionDown) }
            compose.waitForIdle()
        }
        capture("tv-home-browsing")
    }

    @Test
    fun fullWithoutContinueWatching() {
        show(HomeSamples.fullWithTitleHero)
        capture("tv-home-title-hero")
    }

    @Test
    fun partialFailure() {
        show(HomeSamples.partialFailure)
        capture("tv-home-partial-failure")
    }

    @Test
    fun emptyBecauseNothingAnswered() {
        show(HomeSamples.empty)
        capture("tv-home-empty")
    }

    @Test
    fun noCatalogs() {
        show(HomeSamples.noCatalogs)
        capture("tv-home-no-catalogs")
    }

    @Test
    fun noCatalogsAfterCinemetaFailed() {
        show(HomeSamples.cinemetaFailed)
        capture("tv-home-no-catalogs-failed")
    }

    @Test
    fun noAddons() {
        show(HomeSamples.noAddons)
        capture("tv-home-no-addons")
    }
}
