package codes.afk.velvet.core.designsystem.preview

import androidx.compose.runtime.Composable
import codes.afk.velvet.core.designsystem.focus.DepthFocusStyle
import codes.afk.velvet.core.designsystem.focus.LoupeFocusStyle
import codes.afk.velvet.core.designsystem.theme.FormFactor

@PreviewTv
@Composable
private fun TvControlsPreview() {
    PreviewSurface(FormFactor.Tv) { TvControlsSample() }
}

@PreviewTv
@Composable
private fun TvCardsPreview() {
    PreviewSurface(FormFactor.Tv) { TvCardsSample() }
}

@PreviewTv
@Composable
private fun TvLoupeCardsPreview() {
    PreviewSurface(FormFactor.Tv, focusStyle = LoupeFocusStyle) { TvCardsSample() }
}

@PreviewTv
@Composable
private fun TvDepthCardsPreview() {
    PreviewSurface(FormFactor.Tv, focusStyle = DepthFocusStyle) { TvCardsSample() }
}

@PreviewTv
@Composable
private fun TvFocusStyleSwitcherPreview() {
    FocusStyleSwitcherSample()
}

@PreviewTv
@Composable
private fun TvIconsPreview() {
    PreviewSurface(FormFactor.Tv) { IconSheetSample() }
}

@PreviewPhone
@Composable
private fun PhoneControlsPreview() {
    PreviewSurface(FormFactor.Phone) { PhoneControlsSample() }
}

@PreviewPhone
@Composable
private fun PhoneCardsPreview() {
    PreviewSurface(FormFactor.Phone) { PhoneCardsSample() }
}

@PreviewPhone
@Composable
private fun PhoneIconsPreview() {
    PreviewSurface(FormFactor.Phone) { IconSheetSample() }
}
