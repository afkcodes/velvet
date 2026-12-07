package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import kotlin.math.max

/**
 * Where the parts of a paper's live preview stand (`.pv`), phone and TV: a small Home in that paper, its stage of art,
 * the brand's bar, a label, a row of tiles and the accent's progress.
 */
internal class PreviewLayout(
    val height: Dp,
    val stage: Dp,
    val word: Dp,
    val label: Dp,
    val row: Dp,
    val bar: Dp,
    val tiles: Int,
    /** The phone's preview has a second, fainter label under the bar. */
    val secondLabel: Dp?,
) {
    companion object {
        val Phone = PreviewLayout(118.dp, 56.dp, 30.dp, 62.dp, 71.dp, 95.dp, tiles = 3, secondLabel = 102.dp)
        val Tv = PreviewLayout(96.dp, 46.dp, 24.dp, 52.dp, 60.dp, 84.dp, tiles = 4, secondLabel = null)
    }
}

private val Inset = 8.dp
private val SmallCorner = 2.dp
private val WordWidth = 38.dp
private val WordHeight = 5.dp
private val LabelWidth = 40.dp
private val SecondLabelWidth = 28.dp
private val LabelHeight = 4.dp
private val TileWidth = 30.dp
private val TileHeight = 20.dp
private val TileGap = 5.dp
private val TileCorner = 3.dp
private val BarWidth = 30.dp
private val BarHeight = 2.dp
private val Fade = 18.dp
private const val BAR_SHOWN = 0.55f
private const val LABEL_ALPHA = 0.85f
private const val SECOND_LABEL_ALPHA = 0.6f

/** The stage's shade: black at 70 % at its foot, clear 70 % of the way up. */
private const val STAGE_SHADE = 0.7f
private const val STAGE_CLEAR = 0.3f

/** The brand's bar is the words' ink on a picture, on every paper. */
private val WordInk = Color(0xFFF4F2EF)

/**
 * A paper's live preview: [scheme]'s Home in small, drawn in one pass (no child per part). [picture] is the stage's art
 * and [tiles] the row's; without them their boxes are the surface.
 */
internal fun Modifier.paperPreview(
    scheme: VelvetColorScheme,
    layout: PreviewLayout,
    picture: Painter?,
    tiles: List<Painter>,
): Modifier = fillMaxWidth().height(layout.height).drawWithCache { drawPreview(scheme, layout, picture, tiles) }

private fun CacheDrawScope.drawPreview(
    scheme: VelvetColorScheme,
    layout: PreviewLayout,
    picture: Painter?,
    tiles: List<Painter>,
): DrawResult {
    val corner = CornerRadius(VelvetRadius.xs.toPx())
    val stage = Size(size.width, layout.stage.toPx())
    val clear = Color.Black.copy(alpha = 0f)
    val shade =
        Brush.verticalGradient(
            0f to clear,
            STAGE_CLEAR to clear,
            1f to Color.Black.copy(alpha = STAGE_SHADE),
            endY = stage.height,
        )
    val fadeTop = stage.height - Fade.toPx()
    val fade = Brush.verticalGradient(listOf(Color.Transparent, scheme.bg), startY = fadeTop, endY = stage.height)
    val clip = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner)) }
    return onDrawBehind {
        clipPath(clip) {
            drawRect(scheme.bg)
            drawRect(Color.Black, size = stage)
            if (picture != null) drawCover(picture, Offset.Zero, stage)
            drawRect(shade, size = stage)
            // On a dark paper the stage fades into the ground; on the light one it ends straight.
            if (scheme.isDark) drawRect(fade, Offset(0f, fadeTop), Size(size.width, Fade.toPx()))
            drawParts(scheme, layout, tiles)
        }
        drawRoundRect(scheme.line, cornerRadius = corner, style = Stroke(HAIRLINE.toPx()))
    }
}

private fun DrawScope.drawParts(scheme: VelvetColorScheme, layout: PreviewLayout, tiles: List<Painter>) {
    val inset = Inset.toPx()
    val small = CornerRadius(SmallCorner.toPx())
    drawRoundRect(WordInk, Offset(inset, layout.word.toPx()), Size(WordWidth.toPx(), WordHeight.toPx()), small)
    val label = Size(LabelWidth.toPx(), LabelHeight.toPx())
    drawRoundRect(scheme.fg, Offset(inset, layout.label.toPx()), label, small, alpha = LABEL_ALPHA)
    val tile = Size(TileWidth.toPx(), TileHeight.toPx())
    val tileCorner = CornerRadius(TileCorner.toPx())
    repeat(layout.tiles) { i ->
        val at = Offset(inset + i * (tile.width + TileGap.toPx()), layout.row.toPx())
        drawRoundRect(scheme.surface2, at, tile, tileCorner)
        tiles.getOrNull(i)?.let { drawCover(it, at, tile) }
        drawRoundRect(scheme.line, at, tile, tileCorner, style = Stroke(HAIRLINE.toPx()))
    }
    val bar = Size(BarWidth.toPx(), BarHeight.toPx())
    val barAt = Offset(inset, layout.bar.toPx())
    drawRoundRect(scheme.track, barAt, bar, small)
    drawRoundRect(scheme.accent, barAt, Size(bar.width * BAR_SHOWN, bar.height), small)
    layout.secondLabel?.let {
        val second = Size(SecondLabelWidth.toPx(), LabelHeight.toPx())
        drawRoundRect(scheme.fg, Offset(inset, it.toPx()), second, small, alpha = LABEL_ALPHA * SECOND_LABEL_ALPHA)
    }
}

/** [painter] cut to fill [size] at [at] (CSS's `object-fit: cover`), centred. */
internal fun DrawScope.drawCover(painter: Painter, at: Offset, size: Size) {
    val source = painter.intrinsicSize
    val known = source != Size.Unspecified && source.width > 0f && source.height > 0f
    val scale = if (known) max(size.width / source.width, size.height / source.height) else 1f
    val drawn = if (known) Size(source.width * scale, source.height * scale) else size
    clipRect(at.x, at.y, at.x + size.width, at.y + size.height) {
        translate(at.x + (size.width - drawn.width) / 2f, at.y + (size.height - drawn.height) / 2f) {
            with(painter) { draw(drawn) }
        }
    }
}
