package codes.afk.velvet.feature.player.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen

/** The TV canvas of the standards and the TV mock: 960 x 540 dp, television UI mode. */
@Preview(
    name = "TV",
    widthDp = 960,
    heightDp = 540,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
private annotation class PreviewTv

/** The phone mock held sideways (`phone-player`, 915 x 412 dp): the player turns to landscape. */
@Preview(name = "Phone", widthDp = 915, heightDp = 412, showBackground = true, backgroundColor = 0xFF000000)
private annotation class PreviewPhone

/** The phone mock held upright (`phone-upright`, 412 x 915 dp). */
@Preview(name = "Phone upright", widthDp = 412, heightDp = 915, showBackground = true, backgroundColor = 0xFF000000)
private annotation class PreviewUpright

@PreviewTv
@Composable
private fun PlayerTvPreview() {
    VelvetTheme(FormFactor.Tv) { PlayerTvScreen(MockSamples.tv, MockSamples.tvLive(), NoActions) }
}

@PreviewTv
@Composable
private fun PlayerTvOverWhitePreview() {
    VelvetTheme(FormFactor.Tv) { PlayerTvScreen(MockSamples.tv, MockSamples.tvLive(TestCard.White), NoActions) }
}

@PreviewPhone
@Composable
private fun PlayerPhonePreview() {
    VelvetTheme(FormFactor.Phone) {
        PlayerPhoneScreen(MockSamples.phone, MockSamples.phoneLive(), NoActions, SampleLevels)
    }
}

@PreviewPhone
@Composable
private fun PlayerPhoneOverBarsPreview() {
    VelvetTheme(FormFactor.Phone) {
        PlayerPhoneScreen(MockSamples.phone, MockSamples.phoneLive(TestCard.Bars), NoActions, SampleLevels)
    }
}

@PreviewUpright
@Composable
private fun PlayerUprightPreview() {
    VelvetTheme(FormFactor.Phone) {
        PlayerPhoneScreen(MockSamples.phone, MockSamples.phoneLive(upright = true), NoActions, SampleLevels)
    }
}
