package codes.afk.velvet.core.designsystem.tv

import android.os.Build
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.fog.FogGlass
import codes.afk.velvet.core.designsystem.preview.FogSample
import codes.afk.velvet.core.designsystem.preview.IconSheetSample
import codes.afk.velvet.core.designsystem.preview.PreviewSurface
import codes.afk.velvet.core.designsystem.preview.rememberSampleArtwork
import codes.afk.velvet.core.designsystem.support.TvScreenshotTest
import codes.afk.velvet.core.designsystem.support.TypeSpecimen
import codes.afk.velvet.core.designsystem.theme.FormFactor
import org.junit.Test
import org.robolectric.annotation.Config

/** Fog glass, the icon sheet and the type scale on TV. */
class TvOtherScreenshotTest : TvScreenshotTest() {
    private val fog = DpSize(660.dp, 450.dp)

    @Test
    fun fogGlassWithLiveBlur() {
        compose.setContent {
            PreviewSurface(FormFactor.Tv) { FogSample(liveBlur = true, fogSize = fog, inset = 60.dp) }
        }
        capture("tv-fog-live-blur")
    }

    @Test
    fun fogGlassWithTheDownscaledCopyUsedBelowAndroid12() {
        compose.setContent {
            PreviewSurface(FormFactor.Tv) { FogSample(liveBlur = false, fogSize = fog, inset = 60.dp) }
        }
        capture("tv-fog-downscaled-copy")
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.R])
    fun fogGlassOnAndroid11ChoosesTheDownscaledCopyByItself() {
        compose.setContent {
            PreviewSurface(FormFactor.Tv) {
                FogGlass(
                    artwork = rememberSampleArtwork(index = 1, width = 960, height = 540),
                    modifier = Modifier.size(fog),
                )
            }
        }
        capture("tv-fog-android-11")
    }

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
