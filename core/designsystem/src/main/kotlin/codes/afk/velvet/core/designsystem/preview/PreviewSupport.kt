package codes.afk.velvet.core.designsystem.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import codes.afk.velvet.core.designsystem.focus.FocusStyle
import codes.afk.velvet.core.designsystem.focus.ProjectorFocusStyle
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The TV canvas of the standards: 960 x 540 dp, television UI mode. */
@Preview(
    name = "TV",
    widthDp = 960,
    heightDp = 540,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
    backgroundColor = 0xFF000000,
)
internal annotation class PreviewTv

/** The phone canvas of the standards: 412 x 915 dp. */
@Preview(name = "Phone", widthDp = 412, heightDp = 915, showBackground = true, backgroundColor = 0xFF000000)
internal annotation class PreviewPhone

/** The ground of every screen, with the theme for [formFactor] around it. */
@Composable
internal fun PreviewSurface(
    formFactor: FormFactor,
    modifier: Modifier = Modifier,
    tint: TitleTint = TitleTint.Default,
    focusStyle: FocusStyle = ProjectorFocusStyle,
    content: @Composable () -> Unit,
) {
    VelvetTheme(formFactor, titleTint = tint, focusStyle = focusStyle) {
        Box(modifier.fillMaxSize().background(VelvetColors.ground)) { content() }
    }
}

/** The accents of the titles in design/DESIGN.md: The Odyssey, Dexter and Slow Horses. */
internal val SampleTints =
    listOf(
        TitleTint(Color(0xFFE18F70), Color(0xFF5A2F22)),
        TitleTint(Color(0xFF5BACF6), Color(0xFF173A5C)),
        TitleTint(Color(0xFF79D1D8), Color(0xFF1B4448)),
    )

/** Made-up artwork: no real posters in previews or tests, and the same pixels every time. */
@Composable
internal fun rememberSampleArtwork(index: Int, width: Int = 320, height: Int = 480): Painter =
    remember(index, width, height) { BitmapPainter(sampleArtwork(index, width, height)) }

private const val LIGHT_RADIUS = 0.28f
private const val LIGHT_X = 0.7f
private const val LIGHT_Y = 0.28f
private const val BAND_TOP = 0.62f
private const val BAND_HEIGHT = 0.12f

private fun sampleArtwork(index: Int, width: Int, height: Int): ImageBitmap {
    val tint = SampleTints[index % SampleTints.size]
    val bitmap = ImageBitmap(width, height)
    val size = Size(width.toFloat(), height.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), size) {
        drawRect(Brush.verticalGradient(listOf(tint.tint, tint.deep, Color.Black)))
        // A light source and a dark band keep the picture from being a flat gradient, so a halo has something to spill.
        drawCircle(
            Color.White.copy(alpha = 0.55f),
            radius = size.minDimension * LIGHT_RADIUS,
            center = Offset(size.width * LIGHT_X, size.height * LIGHT_Y),
        )
        drawRect(
            Color.Black.copy(alpha = 0.45f),
            topLeft = Offset(0f, size.height * BAND_TOP),
            size = Size(size.width, size.height * BAND_HEIGHT),
        )
    }
    return bitmap
}
