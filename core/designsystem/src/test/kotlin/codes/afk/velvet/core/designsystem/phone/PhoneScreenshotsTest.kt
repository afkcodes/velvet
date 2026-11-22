package codes.afk.velvet.core.designsystem.phone

import androidx.compose.ui.test.down
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.preview.FogSample
import codes.afk.velvet.core.designsystem.preview.IconSheetSample
import codes.afk.velvet.core.designsystem.preview.PhoneButtonsSample
import codes.afk.velvet.core.designsystem.preview.PhoneCardsSample
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.SampleTints
import codes.afk.velvet.core.designsystem.support.PhoneScreenshotTest
import codes.afk.velvet.core.designsystem.support.TypeSpecimen
import codes.afk.velvet.core.designsystem.theme.FormFactor
import org.junit.Test

/** Every phone component at rest and while pressed, plus fog glass, the icon sheet and the type scale. */
class PhoneScreenshotsTest : PhoneScreenshotTest() {
    private val fog = DpSize(412.dp, 420.dp)

    private fun press(tag: String) {
        compose.onNodeWithTag(tag).performTouchInput { down(center) }
        compose.waitForIdle()
    }

    @Test
    fun buttonsAtRest() {
        compose.setContent { PreviewSurface(FormFactor.Phone, tint = SampleTints[1]) { PhoneButtonsSample() } }
        capture("phone-buttons-rest")
    }

    @Test
    fun primaryButtonPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone, tint = SampleTints[1]) { PhoneButtonsSample() } }
        press("button:play")
        capture("phone-buttons-primary-pressed")
    }

    @Test
    fun secondaryButtonPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone, tint = SampleTints[1]) { PhoneButtonsSample() } }
        press("button:streams")
        capture("phone-buttons-secondary-pressed")
    }

    @Test
    fun cardsAtRest() {
        compose.setContent { PreviewSurface(FormFactor.Phone, tint = SampleTints[1]) { PhoneCardsSample() } }
        capture("phone-cards-rest")
    }

    @Test
    fun posterPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone, tint = SampleTints[1]) { PhoneCardsSample() } }
        press("poster:1")
        capture("phone-cards-poster-pressed")
    }

    @Test
    fun wideCardPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone, tint = SampleTints[1]) { PhoneCardsSample() } }
        press("wide:0")
        capture("phone-cards-wide-pressed")
    }

    @Test
    fun fogGlassWithLiveBlur() {
        compose.setContent {
            PreviewSurface(FormFactor.Phone) { FogSample(liveBlur = true, fogSize = fog, inset = 24.dp) }
        }
        capture("phone-fog-live-blur")
    }

    @Test
    fun fogGlassWithTheDownscaledCopy() {
        compose.setContent {
            PreviewSurface(FormFactor.Phone) { FogSample(liveBlur = false, fogSize = fog, inset = 24.dp) }
        }
        capture("phone-fog-downscaled-copy")
    }

    @Test
    fun iconSheet() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { IconSheetSample() } }
        capture("phone-icons")
    }

    @Test
    fun typeScale() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { TypeSpecimen() } }
        capture("phone-type-scale")
    }
}
