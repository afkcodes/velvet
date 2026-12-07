package codes.afk.velvet.feature.player

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.ScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.allowWindowBlurs
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.PhoneSamples
import codes.afk.velvet.feature.player.preview.PreviewLive
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.SourcesSamples
import codes.afk.velvet.feature.player.preview.phoneLive
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.robolectric.annotation.Config

private const val LANDSCAPE = "w873dp-h393dp-land-440dpi"

/** A thumb's 48 dp, less what laying out in whole pixels at 2.75x can take off it. */
private const val MIN_TARGET_DP = 47.9f
private const val UPRIGHT = "w393dp-h873dp-port-440dpi"

/** The player's Sources on the phone, as the approved mock has them, and the options bar that opens them. */
@Config(qualifiers = LANDSCAPE)
class PlayerSourcesScreenshotTest : ScreenshotTest() {
    @Before
    fun glassAndArt() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
        allowWindowBlurs()
    }

    private fun show(state: PlayerUiState, live: PreviewLive = phoneLive()) {
        compose.setContent { VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(state, live, NoActions, SampleLevels) } }
        compose.waitForIdle()
    }

    @Test
    fun theOnePlayingInItsCard() {
        show(SourcesSamples.phone)
        capture("phone-player-sources")
    }

    @Test
    fun scrolledToTheFakeOne() {
        show(SourcesSamples.phone)
        compose.onNodeWithTag("sources:list").performScrollToNode(hasTestTag("source:a/4"))
        compose.waitForIdle()
        capture("phone-player-sources-scrolled")
    }

    @Test
    fun overABrightFrame() {
        show(SourcesSamples.phone, phoneLive(bright = true))
        capture("phone-player-sources-bright")
    }

    @Test
    fun whileTheAddOnsAreAsked() {
        show(SourcesSamples.phoneLooking)
        capture("phone-player-sources-looking")
    }

    @Test
    fun whenNobodyHasIt() {
        show(SourcesSamples.phoneNone)
        capture("phone-player-sources-none")
    }

    @Test
    @Config(qualifiers = LANDSCAPE, fontScale = 1.3f)
    fun atLargerType() {
        show(SourcesSamples.phone)
        capture("phone-player-sources-large-type")
    }

    @Test
    @Config(qualifiers = UPRIGHT)
    fun upright() {
        show(SourcesSamples.phone)
        capture("phone-player-sources-portrait")
    }

    @Test
    @Config(qualifiers = LANDSCAPE, fontScale = 1.3f)
    fun theBarAtLargerType() {
        show(PhoneSamples.playing)
        capture("phone-player-controls-large-type")
    }

    @Test
    @Config(qualifiers = UPRIGHT)
    fun theBarUpright() {
        show(PhoneSamples.playing)
        capture("phone-player-controls-portrait")
    }

    /** Every button of the bar, whole and inside it: "More", the last, its 48 dp wide. */
    private fun assertTheBarFits() {
        val bar = compose.onNodeWithTag("player:options").getBoundsInRoot()
        val inside = listOf("open-episodes", "open-subtitles", "open-audio", "open-speed", "open-sources", "next")
        inside.forEach {
            val button = compose.onNodeWithTag("player:$it").getBoundsInRoot()
            assertTrue("$it is ${button.right - button.left} wide", (button.right - button.left).value >= MIN_TARGET_DP)
        }
        val more = compose.onNodeWithTag("player:open-menu").getBoundsInRoot()
        assertEquals(48f, (more.right - more.left).value, 0.5f)
        assertEquals(bar.right.value, more.right.value, 0.5f)
    }

    @Test
    fun theBarFitsWithEpisodesAndNextPresentAndSaysWhatEachIsSetTo() {
        show(PhoneSamples.playing)

        assertTheBarFits()
        compose.onNodeWithText("Atmos", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = LANDSCAPE, fontScale = 1.3f)
    fun atLargerTypeTheBarFitsWithoutWhatEachIsSetTo() {
        show(PhoneSamples.playing)

        assertTheBarFits()
        compose.onNodeWithText("Atmos", useUnmergedTree = true).assertIsNotDisplayed()
    }
}

/** The player's Sources on TV (960 x 540 dp), in the side panel. */
class PlayerSourcesTvScreenshotTest : TvScreenshotTest() {
    private fun show(state: PlayerUiState) {
        compose.setContent { VelvetTheme(FormFactor.Tv) { PlayerTvScreen(state, PreviewLive(), NoActions) } }
        compose.waitForIdle()
    }

    @Test
    fun withFocusOnTheOnePlaying() {
        show(SourcesSamples.tv)
        capture("tv-player-sources")
    }

    @Test
    fun whenNobodyAnswers() {
        show(SourcesSamples.tvNone)
        capture("tv-player-sources-none")
    }
}
