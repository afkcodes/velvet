package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ShadeStop
import codes.afk.velvet.core.designsystem.motion.Arrives
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.BackdropBaker
import codes.afk.velvet.core.ui.BackdropLook
import codes.afk.velvet.core.ui.rememberBackdropPixels
import codes.afk.velvet.core.ui.rememberBakedBackdrop
import kotlin.math.roundToInt

// The TV series mock's `.ts .art`: 740 by 416 at the top right, anchored at 70 % 20 %, fading into the page from its
// left (the ground, 84 % at 22 %, 46 % at 50 %, clear at 74 %) and at its foot (the ground, 55 % at 22 %, clear at
// 48 %). The left's middle stop is the mock's 40 % nudged to 46 %: over a white picture the story's quiet words keep
// 4.5:1 to the end of their 440 dp (4.2 at 40 %). On Paper the stage ends straight where the episodes begin, and the
// foot's fade (Home's on Paper: 70 % at 22 %, clear at 50 %) with it.
private val ArtWidth = 740.dp
private val ArtHeight = 416.dp
private val PaperArtHeight = 304.dp
private val ArtAlignment = BiasAlignment(horizontalBias = .4f, verticalBias = -.6f)
private val FromLeft =
    listOf(ShadeStop(0f, 1f), ShadeStop(.22f, .84f), ShadeStop(.5f, .46f), ShadeStop(.74f, 0f), ShadeStop(1f, 0f))
private val AtFoot = listOf(ShadeStop(0f, 1f), ShadeStop(.22f, .55f), ShadeStop(.48f, 0f), ShadeStop(1f, 0f))
private val AtPaperFoot = listOf(ShadeStop(0f, 1f), ShadeStop(.22f, .7f), ShadeStop(.5f, 0f), ShadeStop(1f, 0f))

/**
 * The title's picture at the top right of its TV page, fading into the stage's ground: the picture and its shades are
 * one opaque picture baked off the main thread on [baker] (`rememberBakedBackdrop`, at the size this device makes
 * backdrops), drawn in one pass and nothing under it. A picture baked a moment ago (the page opened again from the
 * player) is there at once; one that arrives fades in once, painted at an alpha with no layer. [onPaper]: the stage
 * ends straight where the episodes begin.
 */
@Composable
internal fun TvTitleArt(url: String?, onPaper: Boolean, baker: BackdropBaker, modifier: Modifier = Modifier) {
    if (url == null) return
    val height = if (onPaper) PaperArtHeight else ArtHeight
    val ground = VelvetTheme.colors.bg
    val look = remember(ground, onPaper) { lookOf(ground, height, onPaper) }
    val pixels = rememberBackdropPixels(ArtWidth, height)
    val picture = rememberBakedBackdrop(url, pixels, look, baker.context).value?.picture
    val shown = remember { Animatable(if (picture != null) 1f else 0f) }
    LaunchedEffect(picture != null) { if (picture != null) shown.animateTo(1f, Arrives.fade()) }
    Spacer(
        modifier.overhang().size(ArtWidth, height).testTag("detail:art").drawBehind {
            val image = picture ?: return@drawBehind
            val alpha = shown.value
            if (alpha > 0f) {
                drawImage(
                    image,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    alpha = alpha.coerceAtMost(1f),
                )
            }
        }
    )
}

/** The picture filling its box, under its shades into [ground] from its left and at its foot. */
private fun lookOf(ground: Color, height: Dp, onPaper: Boolean): BackdropLook =
    BackdropLook(
        ground = ground,
        stage = DpSize(ArtWidth, height),
        art = DpRect(0.dp, 0.dp, ArtWidth, height),
        alignment = ArtAlignment,
        left = FromLeft,
        foot = if (onPaper) AtPaperFoot else AtFoot,
        footAt = height,
        footHeight = height,
    )

/**
 * Laid out as tall as nothing: the picture reaches down behind the episodes, and the words, not the picture, decide
 * where they begin.
 */
private fun Modifier.overhang(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    layout(placeable.width, 0) { placeable.place(0, 0) }
}
