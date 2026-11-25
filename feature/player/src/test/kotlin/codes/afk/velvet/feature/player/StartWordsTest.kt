package codes.afk.velvet.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.ui.phone.StartWords
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

/**
 * The start screen's rhythm, as `pl-start` draws it: logo, 26, ring, 16, episode, 6, release (a film has no episode).
 */
@Config(qualifiers = "w873dp-h393dp-land-440dpi")
class StartWordsTest : ScreenshotTest() {
    @Before
    fun fakeArtwork() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(logo: String, what: String?) {
        val starting =
            StartingUi(
                what = what,
                logo = logo,
                backdrop = null,
                release = ReleaseUi(persistentListOf("4K", "Dolby Vision", "Atmos"), "RealDebrid"),
            )
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { StartWords(starting, "Obsession", percent = 100) }
            }
        }
        compose.waitForIdle()
    }

    private fun bounds(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()

    private fun assertDp(expected: Dp, actual: Dp) = assertEquals(expected.value, actual.value, TOLERANCE)

    @Test
    fun aWideLogoSitsTwentySixAboveTheRingWithNoRoomUnderIt() {
        show(WIDE_LOGO, what = null)
        // 5:1 fits the 260 width: 260 x 52, not the 72 the box allows.
        compose.onNodeWithTag("player:starting:logo").assertWidthIsEqualTo(260.dp).assertHeightIsEqualTo(52.dp)
        assertDp(26.dp, bounds("player:starting:ring").top - bounds("player:starting:logo").bottom)
    }

    @Test
    fun aTallLogoSitsTwentySixAboveTheRingWithNoRoomUnderIt() {
        show(TALL_LOGO, what = null)
        // 1:2 fits the 72 height: 36 x 72.
        compose.onNodeWithTag("player:starting:logo").assertWidthIsEqualTo(36.dp).assertHeightIsEqualTo(72.dp)
        assertDp(26.dp, bounds("player:starting:ring").top - bounds("player:starting:logo").bottom)
    }

    @Test
    fun aLogoWithClearMarginsIsMeasuredFromItsLettering() {
        show(MARGINS_LOGO, what = null)
        // 360 x 180 with the lettering in the middle 90: trimmed (and one pixel kept) it is 360 x 92, which fits the
        // 260 width at 260 x 66, not the 144 x 72 its whole picture would.
        val logo = bounds("player:starting:logo")
        assertDp(260.dp, logo.right - logo.left)
        assertDp(66.dp, logo.bottom - logo.top)
        assertDp(26.dp, bounds("player:starting:ring").top - logo.bottom)
    }

    @Test
    fun aLogoThatCannotBeLoadedGivesWayToTheTitlesNameTwentySixAboveTheRing() {
        show(MISSING_LOGO, what = null)
        compose.onNodeWithText("Obsession").assertIsDisplayed()
        assertDp(26.dp, bounds("player:starting:ring").top - bounds("player:starting:logo").bottom)
    }

    @Test
    fun aFilmsReleaseStandsWhereTheEpisodeWould() {
        show(WIDE_LOGO, what = null)
        assertDp(16.dp, bounds("player:starting:release").top - bounds("player:starting:ring").bottom)
    }

    @Test
    fun anEpisodeIsSixteenBelowTheRingAndItsReleaseSixBelowIt() {
        show(WIDE_LOGO, what = "S2, E3 · Who Is Alive?")
        val episode = compose.onNodeWithText("S2, E3 · Who Is Alive?").getUnclippedBoundsInRoot()
        assertDp(16.dp, episode.top - bounds("player:starting:ring").bottom)
        assertDp(6.dp, bounds("player:starting:release").top - episode.bottom)
    }

    @Test
    fun theGroupStaysCentredOnTheScreenBothWays() {
        show(WIDE_LOGO, what = null)
        val logo = bounds("player:starting:logo")
        val release = bounds("player:starting:release")
        val ring = bounds("player:starting:ring")
        assertDp(393.dp - release.bottom, logo.top)
        assertDp(873.dp / 2, (ring.left + ring.right) / 2)
        assertDp(873.dp / 2, (release.left + release.right) / 2)
    }

    private companion object {
        const val WIDE_LOGO = "https://img.example.net/wide-logo.png"
        const val MARGINS_LOGO = "https://img.example.net/margins-logo.png"
        const val TALL_LOGO = "https://img.example.net/tall-logo.png"
        const val MISSING_LOGO = "https://img.example.net/missing-logo.png"
        const val TOLERANCE = 0.6f
    }
}
