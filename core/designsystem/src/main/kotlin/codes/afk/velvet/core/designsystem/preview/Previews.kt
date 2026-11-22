package codes.afk.velvet.core.designsystem.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.DepthFocusStyle
import codes.afk.velvet.core.designsystem.focus.LoupeFocusStyle
import codes.afk.velvet.core.designsystem.theme.FormFactor

@PreviewTv
@Composable
private fun TvButtonsPreview() {
    PreviewSurface(FormFactor.Tv) { TvButtonsSample() }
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
private fun TvFogGlassPreview() {
    PreviewSurface(FormFactor.Tv) { FogSample(liveBlur = true, fogSize = TvFog, inset = TvFogInset) }
}

@PreviewTv
@Composable
private fun TvIconsPreview() {
    PreviewSurface(FormFactor.Tv) { IconSheetSample() }
}

@PreviewPhone
@Composable
private fun PhoneButtonsPreview() {
    PreviewSurface(FormFactor.Phone) { PhoneButtonsSample() }
}

@PreviewPhone
@Composable
private fun PhoneCardsPreview() {
    PreviewSurface(FormFactor.Phone) { PhoneCardsSample() }
}

@PreviewPhone
@Composable
private fun PhoneFogGlassPreview() {
    PreviewSurface(FormFactor.Phone) { FogSample(liveBlur = true, fogSize = PhoneFog, inset = PhoneFogInset) }
}

@PreviewPhone
@Composable
private fun PhoneIconsPreview() {
    PreviewSurface(FormFactor.Phone) { IconSheetSample() }
}

private val TvFog = DpSize(660.dp, 450.dp)
private val TvFogInset = 60.dp
private val PhoneFog = DpSize(412.dp, 420.dp)
private val PhoneFogInset = 24.dp
