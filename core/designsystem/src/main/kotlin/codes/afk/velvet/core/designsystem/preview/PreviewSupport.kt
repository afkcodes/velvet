package codes.afk.velvet.core.designsystem.preview

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.hanji.ArtHairline
import codes.afk.velvet.core.designsystem.theme.Accent
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.Paper
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.tvWidth

/** The TV canvas of the standards: 960 x 540 dp, television UI mode. */
@Preview(
    name = "TV",
    widthDp = 960,
    heightDp = 540,
    uiMode = Configuration.UI_MODE_TYPE_TELEVISION,
    showBackground = true,
    backgroundColor = 0xFF0E0E10,
)
internal annotation class PreviewTv

/** The phone canvas of the standards: 412 x 915 dp. */
@Preview(name = "Phone", widthDp = 412, heightDp = 915, showBackground = true, backgroundColor = 0xFF0E0E10)
internal annotation class PreviewPhone

/** Uta's page colour, with the theme for [formFactor] around it: the components that have not moved to Hanji yet. */
@Composable
internal fun PreviewSurface(formFactor: FormFactor, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    VelvetTheme(formFactor) { Box(modifier.fillMaxSize().background(VelvetColors.page)) { content() } }
}

/** [paper] with [accent], the theme for [formFactor] around it: Hanji's components as a screen draws them. */
@Composable
internal fun PaperSurface(
    formFactor: FormFactor,
    paper: Paper,
    accent: Accent,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    VelvetTheme(formFactor, paper, accent) {
        Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg)) { content() }
    }
}

/** Three muted palettes for made-up artwork (top, bottom); no real posters in previews or tests. */
private val SamplePalettes =
    listOf(
        Color(0xFF8A5A44) to Color(0xFF2B1A14),
        Color(0xFF3F6E9A) to Color(0xFF121E2C),
        Color(0xFF4F8A8E) to Color(0xFF132326),
    )

/** Made-up artwork: the same pixels every time. */
@Composable
internal fun rememberSampleArtwork(index: Int, width: Int = 320, height: Int = 480): Painter =
    remember(index, width, height) { BitmapPainter(sampleArtwork(index, width, height)) }

/**
 * Made-up artwork for a TV card of [kind], cut as a TV card's picture comes (`TvCard` draws it with no clip): its
 * corners rounded and the art's hairline in it, so that, drawn at the card's width, they are the art's.
 */
@Composable
internal fun rememberSampleCardArtwork(index: Int, kind: CardKind, width: Int = 320, height: Int = 480): Painter {
    val density = LocalDensity.current
    val line = VelvetTheme.colors.line
    return remember(index, kind, width, height, density, line) {
        // Sample pixels per pixel of the card on screen.
        val scale = width / with(density) { kind.tvWidth.toPx() }
        val radius = with(density) { VelvetRadius.sm.toPx() } * scale
        val rim = with(density) { ArtHairline.toPx() } * scale
        val sample = sampleArtwork(index, width, height)
        val cut = ImageBitmap(width, height)
        val corners =
            Path().apply { addRoundRect(RoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius, radius)) }
        val hairline =
            Paint().apply {
                style = PaintingStyle.Stroke
                strokeWidth = rim
                color = line
            }
        Canvas(cut).apply {
            clipPath(corners)
            drawImage(sample, Offset.Zero, Paint())
            val half = rim / 2f
            drawRoundRect(half, half, width - half, height - half, radius - half, radius - half, hairline)
        }
        BitmapPainter(cut)
    }
}

private const val LIGHT_RADIUS = 0.28f
private const val LIGHT_X = 0.7f
private const val LIGHT_Y = 0.28f
private const val BAND_TOP = 0.62f
private const val BAND_HEIGHT = 0.12f

private fun sampleArtwork(index: Int, width: Int, height: Int): ImageBitmap {
    val (top, bottom) = SamplePalettes[index % SamplePalettes.size]
    val bitmap = ImageBitmap(width, height)
    val size = Size(width.toFloat(), height.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), size) {
        drawRect(Brush.verticalGradient(listOf(top, bottom, Color.Black)))
        // A light source and a dark band keep the picture from being a flat gradient.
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
