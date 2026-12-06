package codes.afk.velvet.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.StateRestorationTester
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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** Where Home's rows stand on TV (960 x 540 dp) as the screen comes back. */
@OptIn(ExperimentalTestApi::class)
class HomeTvRowsTest : TvScreenshotTest() {
    private val destinations = persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series)

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun card(description: String) = compose.onNode(hasContentDescription(description) and hasClickAction())

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun aRowFocusedAfterTheScreenComesBackStandsWhereFocusedRowsStand() {
        val restoration = StateRestorationTester(compose)
        var restoreKey: String? by mutableStateOf(null)
        restoration.setContent {
            VelvetTheme(FormFactor.Tv) {
                HomeTvScreen(HomeSamples.full, destinations, RecordingActions(), {}, restoreKey)
            }
        }
        compose.waitForIdle()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        val focusedRowTop = card("Harbour Lights").assertIsFocused().getUnclippedBoundsInRoot().top
        press(Key.DirectionDown)
        card("Slow Current").assertIsFocused()
        // Away to a title's page and back: the screen is built again from what it saved, with focus where it was.
        restoreKey = "cinemeta/series/top/tt200"
        restoration.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        card("Slow Current").assertIsFocused()
        press(Key.DirectionUp)
        val movies = card("Harbour Lights").assertIsFocused()
        assertEquals("the row above comes down to where a focused row stands", focusedRowTop, movies.top())
    }

    private fun SemanticsNodeInteraction.top() = getUnclippedBoundsInRoot().top
}
