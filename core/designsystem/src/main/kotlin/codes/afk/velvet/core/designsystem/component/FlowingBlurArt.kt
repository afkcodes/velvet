package codes.afk.velvet.core.designsystem.component

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.blurRadiusFor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Where a hero anchors its art (`object-position: 50% 30%`, the mock's), and where every tile cut from a title's
 * backdrop anchors it too: a tile is its title page's hero in small (the owner, 2026-11-23).
 */
public val HeroArtAlignment: BiasAlignment = BiasAlignment(horizontalBias = 0f, verticalBias = -.4f)

/**
 * Below Android 12 the one soft copy stands for the five, from where the second begins to where the fourth is whole.
 */
private val SoftBand = BlurBand(0.dp, 32.dp, 194.dp)

// `.lowshade`: Ink at 0 from 60 dp above where the blur begins, .22 40 dp below it, .42 150 dp below, .55 at the foot.
private val ShadeClearAbove = 60.dp
private val ShadeFirst = 40.dp
private val ShadeSecond = 150.dp
private const val SHADE_FIRST = .22f
private const val SHADE_SECOND = .42f
private const val SHADE_FOOT = .55f

/** `.artwrap`'s mask: the art, its blur and its shade solid to 64 % of the height, gone at the foot. */
private const val SOLID_TO = .64f

/** The art's arrival fade (`Arrives`, 180 ms) and a few frames past it, so the picture is of the art whole. */
private const val BAKE_AFTER_MS = 250L

/**
 * A hero's art as the owner's mock draws it (`.artwrap`, ADR 0015): sharp at the top, then softer and darker all the
 * way down, with no line where the blur ends. Five layers of the art's own blur ([HeroBlurBands]) fade in one after
 * another from [blurTop] (where the words begin, less 27 dp: the caller measures it, as the words' height moves it),
 * over a shade that darkens steadily to the foot, and one mask fades the art, its blur and its shade into what is
 * behind together. The blur samples only the art, never what is behind it.
 *
 * **It costs nothing while it moves.** A platform blur is applied again each time its layer is drawn, and Home's glass
 * draws the hero's stage again every frame a page moves under it: measured on the POCO, five live blurs a page took the
 * render thread's issue of each frame to 7 ms at the median and 14 at p90 while the pager turned. So once [ready] (the
 * art has arrived) and [blurTop] is known, the piece is drawn once into a picture (a quarter of a second later, past
 * the art's arrival fade) and that picture is what is drawn and moved from then on; it is drawn live again only while
 * either changes. Below Android 12 there is no `RenderEffect`: [softArt], the same art decoded very small and drawn
 * large, stands for the five layers. Home's hero draws it at 540 dp; the title page is to draw it at 560.
 *
 * @param blurTop where the blur begins, from the art's top; null until the words are laid out, when the art is sharp.
 * @param ready the art has arrived, so a picture of it is worth keeping.
 * @param solidTo how far down the piece is whole before it fades out at the foot: Home's `.artwrap` 64 %, the title
 *   page's 60 %.
 */
@Composable
public fun FlowingBlurArt(
    art: Painter,
    blurTop: () -> Dp?,
    modifier: Modifier = Modifier,
    softArt: Painter? = null,
    alignment: Alignment = Alignment.Center,
    ready: Boolean = true,
    solidTo: Float = SOLID_TO,
) {
    val layer = rememberGraphicsLayer()
    val picture = remember { BakedPicture() }
    val isReady = rememberUpdatedState(ready)
    val currentTop = rememberUpdatedState(blurTop)
    LaunchedEffect(layer) {
        snapshotFlow { isReady.value to currentTop.value() }
            .collectLatest { (arrived, top) ->
                picture.image = null
                if (arrived && top != null) {
                    delay(BAKE_AFTER_MS)
                    // A piece not drawn yet (laid out off the screen) has nothing recorded to keep: it stays live.
                    if (layer.size.width > 0 && layer.size.height > 0) picture.image = layer.toImageBitmap()
                }
            }
    }
    Box(
        modifier.drawWithContent {
            val image = picture.image
            if (image != null) {
                drawImage(image)
            } else {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            }
        }
    ) {
        LiveArt(art, blurTop, softArt, alignment, solidTo, Modifier.matchParentSize())
    }
}

/** The picture the piece was drawn into, once nothing in it is changing. */
@Stable
private class BakedPicture {
    var image: ImageBitmap? by mutableStateOf(null)
}

/** The piece drawn live: the art, its five blurs and its shade, under one mask. */
@Composable
private fun LiveArt(
    art: Painter,
    blurTop: () -> Dp?,
    softArt: Painter?,
    alignment: Alignment,
    solidTo: Float,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fadeIntoTheRoom(solidTo)) {
        Image(art, null, Modifier.matchParentSize(), alignment, ContentScale.Crop)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Made once for the screen's density: a layer given the same effect keeps the blur it already drew.
            val density = LocalDensity.current
            val effects = remember(density) { HeroBlurBands.map { with(density) { blurEffect(it) } } }
            HeroBlurBands.forEachIndexed { index, band ->
                Image(
                    art,
                    null,
                    Modifier.matchParentSize().band(band, blurTop).graphicsLayer {
                        renderEffect = effects[index]
                        clip = true
                    },
                    alignment,
                    ContentScale.Crop,
                )
            }
        } else if (softArt != null) {
            Image(softArt, null, Modifier.matchParentSize().band(SoftBand, blurTop), alignment, ContentScale.Crop)
        }
        Spacer(Modifier.matchParentSize().lowShade(blurTop))
    }
}

/** The piece's one layer, drawn once and moved, with `.artwrap`'s mask over all of it. */
private fun Modifier.fadeIntoTheRoom(solidTo: Float): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val mask = Brush.verticalGradient(0f to Color.Black, solidTo to Color.Black, 1f to Color.Transparent)
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }

/** [band]'s mask, applied after its blur: clear above [BlurBand.clearAt], whole below [BlurBand.wholeAt]. */
private fun Modifier.band(band: BlurBand, blurTop: () -> Dp?): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}
    .drawWithCache {
        val top = blurTop()
        val mask =
            if (top == null) {
                null
            } else {
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black),
                    startY = (top + band.clearAt).toPx(),
                    endY = (top + band.wholeAt).toPx(),
                )
            }
        onDrawWithContent {
            if (mask != null) {
                drawContent()
                drawRect(mask, blendMode = BlendMode.DstIn)
            }
        }
    }

/** The art's own blur of [band], as CSS `blur(sigma) saturate(s)` draws it. */
@RequiresApi(Build.VERSION_CODES.S)
private fun Density.blurEffect(band: BlurBand): RenderEffect {
    val radius = blurRadiusFor(band.sigma.toPx())
    val blur = PlatformRenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
    if (band.saturation == 1f) return blur.asComposeRenderEffect()
    val matrix = ColorMatrix().apply { setSaturation(band.saturation) }
    return PlatformRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix), blur).asComposeRenderEffect()
}

/** `.lowshade`: darker as the blur grows, to .55 of Ink at the foot. None until the words are laid out. */
private fun Modifier.lowShade(blurTop: () -> Dp?): Modifier = drawWithCache {
    val top = blurTop()?.toPx()
    val shade =
        if (top == null || size.height <= 0f) {
            null
        } else {
            fun at(y: Float) = (y / size.height).coerceIn(0f, 1f)
            Brush.verticalGradient(
                at(top - ShadeClearAbove.toPx()) to VelvetColors.page.copy(alpha = 0f),
                at(top + ShadeFirst.toPx()) to VelvetColors.page.copy(alpha = SHADE_FIRST),
                at(top + ShadeSecond.toPx()) to VelvetColors.page.copy(alpha = SHADE_SECOND),
                1f to VelvetColors.page.copy(alpha = SHADE_FOOT),
            )
        }
    onDrawBehind { shade?.let { drawRect(it) } }
}
