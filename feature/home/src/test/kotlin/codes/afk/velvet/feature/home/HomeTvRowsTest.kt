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
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.CardLightReach
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.preview.HomeSamples
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Where Home's rows stand on TV (960 x 540 dp) as focus moves through them and as the screen comes back. */
@OptIn(ExperimentalTestApi::class)
class HomeTvRowsTest : TvScreenshotTest() {
    private val destinations = persistentListOf(TopDestination.Home, TopDestination.Movies, TopDestination.Series)

    /** The first card of each row of [HomeSamples.full]: continue watching, then the movies, then the series. */
    private val firstCards =
        listOf(
            "Slow Current, S6 · E4 · 3 min left" to CardKind.Wide,
            "Harbour Lights" to CardKind.Poster,
            "Slow Current" to CardKind.Poster,
        )

    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show() {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) { HomeTvScreen(HomeSamples.full, destinations, RecordingActions(), {}, null) }
        }
        compose.waitForIdle()
    }

    private fun card(description: String) = compose.onNode(hasContentDescription(description) and hasClickAction())

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /**
     * The focused card stands where the mock's rows stand (`.th-rows`, 310 dp down a 540 dp screen): its picture inside
     * the screen's overscan margin, its words on the screen, and its light rising from above the row's heading. Below
     * the picture the light runs off the screen's foot, as the mock draws it.
     */
    private fun assertWhollyOnScreen(card: SemanticsNodeInteraction, kind: CardKind, name: String) {
        val bounds = card.getUnclippedBoundsInRoot()
        val window = compose.onRoot().getUnclippedBoundsInRoot()
        val margin = VelvetSpacing.tvOverscan.calculateBottomPadding()
        assertTrue("$name: its top (${bounds.top}) is on the screen", bounds.top >= window.top + margin)
        assertTrue("$name: its foot (${bounds.bottom}) is on the screen", bounds.bottom <= window.bottom)
        val pictureBottom = bounds.top + (bounds.right - bounds.left) / kind.aspectRatio
        assertTrue(
            "$name: its picture ($pictureBottom) is inside the overscan margin",
            pictureBottom <= window.bottom - margin,
        )
        assertTrue(
            "$name: its light (${bounds.top} - $CardLightReach) starts on the screen",
            bounds.top - CardLightReach >= window.top,
        )
    }

    /** Down from Play into each row in turn: its focused card, grown, stands wholly on the screen. */
    @Test
    fun aFocusedCardIsWhollyOnScreen() {
        show()
        firstCards.forEach { (name, kind) ->
            press(Key.DirectionDown)
            assertWhollyOnScreen(card(name).assertIsFocused(), kind, name)
        }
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
        // The row below peeks under the focused one while it is browsed, so Down goes back to the card it left.
        press(Key.DirectionDown)
        assertEquals("and the next one up again", focusedRowTop, card("Slow Current").assertIsFocused().top())
    }

    private fun SemanticsNodeInteraction.top() = getUnclippedBoundsInRoot().top
}
