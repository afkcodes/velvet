package codes.afk.velvet.core.designsystem.component

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * The sheet itself: frost from the top, rounded at the top (its bottom corners stand below the screen), moved by the
 * state's progress in a layer's block. Its glass redraws as it moves over the pages, and what stands on the glass is a
 * layer of its own, drawn again only when it changes.
 *
 * It is as tall as what is on it, at most [tallest] on screen, and as wide as the window. When what is on it changes
 * height while it is up (a list of sources filling in) it grows or shrinks on [Feels.Sheet], the sheet rising, rather
 * than jumping.
 */
@Composable
internal fun SheetSurface(
    state: SheetState,
    content: SheetContent,
    backdrop: Backdrop?,
    tallest: Dp,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = tallest + SheetDims.Radius)
            .offset(y = SheetDims.Radius)
            .graphicsLayer { translationY = (1f - state.progress.value) * size.height }
            .frostGlass(backdrop, SheetDims.Radius, tracks = { state.progress.value }, style = state.glass)
            // What is on the glass, kept as a picture of its own: when the glass under it is drawn again (the player's
            // film, twelve times a second) the rows are laid back as that one picture, not drawn again row by row.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .animateContentSize(Feels.Sheet.spec(IntSize.VisibilityThreshold))
            .padding(top = SheetDims.PaddingTop, bottom = SheetDims.Radius)
            .testTag("sheet")
    ) {
        Grab(Modifier.align(Alignment.CenterHorizontally))
        SheetContentColumn(state, content, fill = false)
    }
}

/**
 * What is on a sheet, in a column: its head, which stays where it is, and under it the body in what is left, which it
 * wraps (or fills, [fill], on a panel as tall as the window), so a list in it scrolls once it is taller; or its actions
 * and the foot under them.
 */
@Composable
internal fun ColumnScope.SheetContentColumn(state: SheetState, content: SheetContent, fill: Boolean) {
    val body = content.body
    content.head?.invoke()
    if (body != null) {
        Box(Modifier.fillMaxWidth().weight(1f, fill = fill)) { body() }
    } else {
        SheetActionRows(content.actions, state::act, Modifier.padding(top = SheetDims.GroupTop))
        Spacer(Modifier.height(sheetFoot()))
    }
}

/**
 * The room under what is on a sheet: the system's bars and the camera's cutout at the window's foot, and 10 dp more
 * (the mock's 34 under its 24 dp home bar). A sheet's [SheetContent.body] ends with it, or with as much under the last
 * row of a list that scrolls, so its last row stands clear of the foot when it is scrolled to the end.
 */
@Composable public fun sheetFoot(): Dp = SheetInsets.asPaddingValues().calculateBottomPadding() + SheetDims.FootGap

/**
 * What a sheet keeps its words clear of: the system's bars and the camera's cutout, on whichever side they are. Not the
 * keyboard, which the host stands the sheet on.
 */
internal val SheetInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** `.grab`: the one mark that says the sheet can be pulled down. */
@Composable
private fun Grab(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(SheetDims.GrabWidth, SheetDims.GrabHeight)
            .clip(RoundedCornerShape(SheetDims.GrabHeight / 2))
            .background(VelvetColors.fg4)
    )
}

/**
 * A sheet's head, the mock's `.shd`: the [art] it is about (a poster, or a still when [wide]), its [title], a [line]
 * under it and, for something under way, how far in ([progress], 0 to 1).
 */
@Composable
public fun SheetHead(
    title: String,
    modifier: Modifier = Modifier,
    line: String? = null,
    art: Painter? = null,
    wide: Boolean = false,
    progress: Float? = null,
) {
    val type = VelvetTheme.typography
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = SheetDims.HeadPaddingSide)
            .padding(top = SheetDims.HeadPaddingTop, bottom = SheetDims.HeadPaddingTop),
        horizontalArrangement = Arrangement.spacedBy(SheetDims.HeadGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (art != null) {
            val shape = RoundedCornerShape(SheetDims.HeadArtRadius)
            Image(
                art,
                contentDescription = null,
                // The card's colour stands behind a picture still on its way.
                modifier =
                    Modifier.size(sheetHeadArtSize(wide))
                        .clip(shape)
                        .background(VelvetColors.card)
                        .border(.5.dp, SheetDims.HeadArtRim, shape),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.weight(1f)) {
            BasicText(title, style = type.sheetHeadTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            line?.let {
                BasicText(it, Modifier.padding(top = SheetDims.HeadLineGap), style = type.sheetHeadLine, maxLines = 1)
            }
            progress?.let { HeadBar(it) }
        }
    }
}

/** The size a [SheetHead] shows its picture at, a still when [wide] and a poster otherwise: decode it at this. */
public fun sheetHeadArtSize(wide: Boolean): DpSize {
    val (width, height) = if (wide) SheetDims.HeadStill else SheetDims.HeadPoster
    return DpSize(width, height)
}

@Composable
private fun HeadBar(progress: Float) {
    val shape = RoundedCornerShape(SheetDims.HeadBarHeight)
    Box(
        Modifier.padding(top = SheetDims.HeadBarGap)
            .size(SheetDims.HeadBarWidth, SheetDims.HeadBarHeight)
            .clip(shape)
            .background(SheetDims.HeadBarTrack)
    ) {
        Box(
            Modifier.fillMaxHeight()
                .width(SheetDims.HeadBarWidth * progress.coerceIn(0f, 1f))
                .background(VelvetColors.fg)
        )
    }
}
