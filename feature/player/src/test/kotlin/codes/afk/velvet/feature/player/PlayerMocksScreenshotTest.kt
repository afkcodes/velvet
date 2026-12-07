package codes.afk.velvet.feature.player

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneLandscapeScreenshotTest
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.core.testing.pixels
import codes.afk.velvet.feature.player.preview.MockSamples
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.TestCard
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
import kotlin.math.abs
import org.junit.Before
import org.junit.Test

/**
 * The TV player as its approved mock draws it (`tv-player`, 960 x 540 dp): the controls up with focus on Sources, over
 * a picture, over a frame of white and over colour bars (`tv-player-white`, `tv-player-bars`).
 */
class PlayerTvMocksTest : TvScreenshotTest() {
    @Before
    fun art() {
        installFakeArtwork(ApplicationProvider.getApplicationContext())
    }

    private fun show(card: TestCard?) {
        compose.setContent {
            VelvetTheme(FormFactor.Tv) { PlayerTvScreen(MockSamples.tv, MockSamples.tvLive(card), NoActions) }
        }
        compose.waitForIdle()
        val unlit = underSources()
        compose.onNodeWithTag("player:open-sources").requestFocus()
        compose.waitForIdle()
        waitForTheTitlesGlow(unlit)
    }

    /** The colour [UNDER_PX] under the Sources pill, past where its focus grows it: its glow's, once it glows. */
    private fun underSources(): Color {
        val sources = compose.onNodeWithTag("player:open-sources").fetchSemanticsNode().boundsInRoot
        val foot = sources.bottom + sources.height * FOCUS_GROWTH + UNDER_PX
        return pixels().color(sources.center.x.toInt(), foot.toInt())
    }

    /**
     * The title's colour is taken from its picture off the main thread: the focused Sources (always the exact accent)
     * glows with it once it is known, and not before. Waits for the glow, so every capture shows the focus the mock
     * does.
     */
    private fun waitForTheTitlesGlow(unlit: Color) {
        compose.waitUntil(TINT_WAIT_MS) { !underSources().isCloseTo(unlit) }
    }

    private fun Color.isCloseTo(other: Color): Boolean =
        abs(red - other.red) < CLOSE && abs(green - other.green) < CLOSE && abs(blue - other.blue) < CLOSE

    private companion object {
        const val TINT_WAIT_MS = 5_000L

        /** A focused button grows 1.06 about its middle: 3 % of its height past each edge. */
        const val FOCUS_GROWTH = .03f

        /** 4 dp at 2x. */
        const val UNDER_PX = 8f
        const val CLOSE = .02f
    }

    @Test
    fun overAPicture() {
        show(card = null)
        capture("tv-player-mock")
    }

    @Test
    fun overWhite() {
        show(TestCard.White)
        capture("tv-player-mock-white")
    }

    @Test
    fun overColourBars() {
        show(TestCard.Bars)
        capture("tv-player-mock-bars")
    }
}

/**
 * The phone player held sideways as its approved mock draws it (`phone-player`, 915 x 412 dp), over a picture, over
 * white and over colour bars (`phone-player-white`, `phone-player-bars`).
 */
class PlayerPhoneMocksTest : PhoneLandscapeScreenshotTest() {
    private fun show(card: TestCard?) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                PlayerPhoneScreen(MockSamples.phone, MockSamples.phoneLive(card), NoActions, SampleLevels)
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun overAPicture() {
        show(card = null)
        capture("phone-player-mock")
    }

    @Test
    fun overWhite() {
        show(TestCard.White)
        capture("phone-player-mock-white")
    }

    @Test
    fun overColourBars() {
        show(TestCard.Bars)
        capture("phone-player-mock-bars")
    }
}

/**
 * The phone player held upright as its approved mock draws it (`phone-upright`, 412 x 915 dp): the film in the middle
 * of black, over a picture and over white (`phone-upright-white`).
 */
class PlayerUprightMocksTest : PhoneScreenshotTest() {
    private fun show(card: TestCard?) {
        compose.setContent {
            VelvetTheme(FormFactor.Phone) {
                PlayerPhoneScreen(
                    MockSamples.phone,
                    MockSamples.phoneLive(card, upright = true),
                    NoActions,
                    SampleLevels,
                )
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun overAPicture() {
        show(card = null)
        capture("phone-upright-mock")
    }

    @Test
    fun overWhite() {
        show(TestCard.White)
        capture("phone-upright-mock-white")
    }
}
