package codes.afk.velvet.core.designsystem.phone

import androidx.compose.ui.test.down
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import codes.afk.velvet.core.designsystem.preview.ArtShadeSample
import codes.afk.velvet.core.designsystem.preview.IconSheetSample
import codes.afk.velvet.core.designsystem.preview.PhoneCardsSample
import codes.afk.velvet.core.designsystem.preview.PhoneControlsSample
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.support.TypeSpecimen
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import org.junit.Test

/** Every phone component at rest and while pressed, plus the shades, the icon sheet and the type scale. */
class PhoneScreenshotsTest : PhoneScreenshotTest() {
    private fun press(tag: String) {
        compose.onNodeWithTag(tag).performTouchInput { down(center) }
        compose.waitForIdle()
    }

    @Test
    fun controlsAtRest() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { PhoneControlsSample() } }
        capture("phone-controls-rest")
    }

    @Test
    fun primaryButtonPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { PhoneControlsSample() } }
        press("button:play")
        capture("phone-controls-primary-pressed")
    }

    @Test
    fun secondaryButtonPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { PhoneControlsSample() } }
        press("button:releases")
        capture("phone-controls-secondary-pressed")
    }

    @Test
    fun cardsAtRest() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { PhoneCardsSample() } }
        capture("phone-cards-rest")
    }

    @Test
    fun posterPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { PhoneCardsSample() } }
        press("poster:1")
        capture("phone-cards-poster-pressed")
    }

    @Test
    fun stillPressed() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { PhoneCardsSample() } }
        press("still:0")
        capture("phone-cards-still-pressed")
    }

    @Test
    fun artShades() {
        compose.setContent { PreviewSurface(FormFactor.Phone) { ArtShadeSample() } }
        capture("phone-art-shades")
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
