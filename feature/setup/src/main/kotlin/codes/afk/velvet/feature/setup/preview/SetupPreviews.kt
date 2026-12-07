package codes.afk.velvet.feature.setup.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.setup.SetupProblem
import codes.afk.velvet.feature.setup.ui.SetupPhoneScreen
import codes.afk.velvet.feature.setup.ui.SetupTvScreen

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

@PreviewTv
@Composable
private fun SetupTvEmptyPreview() {
    VelvetTheme(FormFactor.Tv) { SetupTvScreen(SetupSamples.empty, {}, {}, {}, {}) }
}

@PreviewTv
@Composable
private fun SetupTvAddedPreview() {
    VelvetTheme(FormFactor.Tv) { SetupTvScreen(SetupSamples.addedTwo, {}, {}, {}, {}) }
}

@PreviewPhone
@Composable
private fun SetupPhoneEmptyPreview() {
    VelvetTheme(FormFactor.Phone) { SetupPhoneScreen(SetupSamples.empty, {}, {}, {}, {}) }
}

@PreviewPhone
@Composable
private fun SetupPhoneErrorPreview() {
    VelvetTheme(FormFactor.Phone) { SetupPhoneScreen(SetupSamples.failed(SetupProblem.NotAnAddon), {}, {}, {}, {}) }
}

@PreviewTv
@Composable
private fun SetupTvPaperPreview() {
    VelvetTheme(FormFactor.Tv, Paper.Paper, Accent.Azure) { SetupTvScreen(SetupSamples.addedTwo, {}, {}, {}, {}) }
}

@PreviewPhone
@Composable
private fun SetupPhonePaperPreview() {
    VelvetTheme(FormFactor.Phone, Paper.Paper, Accent.Azure) {
        SetupPhoneScreen(SetupSamples.walled, {}, {}, {}, {}, onOpenSettings = {}, onRestore = {})
    }
}
