package codes.afk.velvet.feature.player.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.ui.phone.PlayerPhoneScreen
import codes.afk.velvet.feature.player.ui.tv.PlayerTvScreen

/** The TV canvas of the standards: 960 x 540 dp, television UI mode. */
@Preview(
    name = "TV",
    widthDp = 960,
    heightDp = 540,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
private annotation class PreviewTv

/** The POCO turned on its side, the size the player's mock is drawn for: the player is landscape. */
@Preview(name = "Phone", widthDp = 873, heightDp = 393, showBackground = true, backgroundColor = 0xFF000000)
private annotation class PreviewPhone

@PreviewTv
@Composable
private fun PlayerTvPreview() {
    VelvetTheme(FormFactor.Tv) { PlayerTvScreen(PlayerSamples.playing, PreviewLive(), NoActions) }
}

@PreviewPhone
@Composable
private fun PlayerPhonePreview() {
    VelvetTheme(FormFactor.Phone) { PlayerPhoneScreen(PhoneSamples.playing, phoneLive(), NoActions, SampleLevels) }
}
