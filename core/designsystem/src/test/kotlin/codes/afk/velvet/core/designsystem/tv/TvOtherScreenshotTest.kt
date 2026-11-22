package codes.afk.velvet.core.designsystem.tv

import codes.afk.velvet.core.designsystem.preview.IconSheetSample
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.support.TypeSpecimen
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.testing.TvScreenshotTest
import org.junit.Test

/** The icon sheet and the type scale on TV. */
class TvOtherScreenshotTest : TvScreenshotTest() {
    @Test
    fun iconSheet() {
        compose.setContent { PreviewSurface(FormFactor.Tv) { IconSheetSample() } }
        capture("tv-icons")
    }

    @Test
    fun typeScale() {
        compose.setContent { PreviewSurface(FormFactor.Tv) { TypeSpecimen() } }
        capture("tv-type-scale")
    }
}
