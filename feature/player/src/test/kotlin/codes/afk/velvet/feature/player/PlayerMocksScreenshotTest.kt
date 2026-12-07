package codes.afk.velvet.feature.player

import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.requestFocus
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.testing.PhoneLandscapeScreenshotTest
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import codes.afk.velvet.core.testing.TvScreenshotTest
import codes.afk.velvet.core.testing.installFakeArtwork
import codes.afk.velvet.feature.player.preview.MockSamples
import codes.afk.velvet.feature.player.preview.NoActions
import codes.afk.velvet.feature.player.preview.SampleLevels
import codes.afk.velvet.feature.player.preview.TestCard
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen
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
        compose.onNodeWithTag("player:open-sources").requestFocus()
        compose.waitForIdle()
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
