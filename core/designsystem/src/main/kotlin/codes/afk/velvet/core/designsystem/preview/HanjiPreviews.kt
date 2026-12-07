package codes.afk.velvet.core.designsystem.preview

import androidx.compose.runtime.Composable
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper

@PreviewPhone
@Composable
private fun HanjiPhoneInkPreview() {
    PaperSurface(FormFactor.Phone, Paper.Ink, Accent.Scarlet) { HanjiPhoneSample() }
}

@PreviewPhone
@Composable
private fun HanjiPhonePaperPreview() {
    PaperSurface(FormFactor.Phone, Paper.Paper, Accent.Azure) { HanjiPhoneSample() }
}

@PreviewPhone
@Composable
private fun HanjiPhoneAppearancePreview() {
    PaperSurface(FormFactor.Phone, Paper.Ink, Accent.Scarlet) { HanjiPhoneAppearanceSample() }
}

@PreviewTv
@Composable
private fun HanjiTvInkPreview() {
    PaperSurface(FormFactor.Tv, Paper.Ink, Accent.Scarlet) { HanjiTvSample() }
}

@PreviewTv
@Composable
private fun HanjiTvPaperPreview() {
    PaperSurface(FormFactor.Tv, Paper.Paper, Accent.Azure) { HanjiTvSample() }
}

@PreviewTv
@Composable
private fun HanjiTvAppearancePreview() {
    PaperSurface(FormFactor.Tv, Paper.Charcoal, Accent.Amber) { HanjiTvAppearanceSample() }
}
