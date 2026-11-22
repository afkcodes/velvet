package codes.afk.velvet.feature.streams.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.streams.StreamsActions
import codes.afk.velvet.feature.streams.ui.phone.StreamsPhoneScreen
import codes.afk.velvet.feature.streams.ui.tv.StreamsTvScreen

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

/** The phone canvas of the standards: 412 x 915 dp. */
@Preview(name = "Phone", widthDp = 412, heightDp = 915, showBackground = true, backgroundColor = 0xFF000000)
private annotation class PreviewPhone

/** Does nothing: a preview shows a screen, it does not use it. */
internal object NoActions : StreamsActions {
    override fun onChoose(key: String) = Unit

    override fun onRetry() = Unit

    override fun onBack() = Unit
}

@PreviewTv
@Composable
private fun StreamsTvPreview() {
    VelvetTheme(FormFactor.Tv) { StreamsTvScreen(StreamsSamples.full, NoActions) }
}

@PreviewPhone
@Composable
private fun StreamsPhonePreview() {
    VelvetTheme(FormFactor.Phone) { StreamsPhoneScreen(StreamsSamples.partial, NoActions) }
}
