package codes.afk.velvet.core.designsystem.component

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ProgressBar
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * The sheet itself (`.pu-sheet`): the paper's `surface2` with a hairline, its corners round, floating 8 dp in from the
 * window's sides and foot, moved by the state's progress in a layer's block. What is on it is clipped to its corners
 * (an outline clip, which costs a television nothing) and drawn again only when it changes.
 *
 * It is as tall as what is on it, at most [tallest] on screen, and as wide as the window less its insets. When what is
 * on it changes height while it is up (a list of sources filling in) it grows or shrinks on [Feels.Sheet], the sheet
 * rising, rather than jumping.
 */
@Composable
internal fun SheetSurface(state: SheetState, content: SheetContent, tallest: Dp, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Column(
        modifier
            .padding(start = SheetDims.Inset, end = SheetDims.Inset, bottom = SheetDims.Inset)
            .fillMaxWidth()
            .heightIn(max = tallest)
            .graphicsLayer {
                // Clear of the screen at 0: its own height and the inset under it.
                translationY = (1f - state.progress.value) * (size.height + SheetDims.Inset.toPx())
                shape = VelvetShapes.lg
                clip = true
            }
            .sheetSurface(colors)
            .animateContentSize(Feels.Sheet.spec(IntSize.VisibilityThreshold))
            .padding(top = SheetDims.PaddingTop)
            .testTag("sheet")
    ) {
        Grab(Modifier.align(Alignment.CenterHorizontally))
        SheetContentColumn(state, content, fill = false)
    }
}

/** The sheet's ground: `surface2` and, inside its edge, a hairline (`box-shadow: inset 0 0 0 1px var(--line)`). */
internal fun Modifier.sheetSurface(colors: VelvetColorScheme): Modifier = drawWithCache {
    val radius = SheetDims.Radius.toPx()
    val line = 1.dp.toPx()
    val stroke = Stroke(line)
    val inner = Size(size.width - line, size.height - line)
    onDrawBehind {
        drawRoundRect(colors.surface2, cornerRadius = CornerRadius(radius))
        drawRoundRect(
            colors.line,
            topLeft = Offset(line / 2f, line / 2f),
            size = inner,
            cornerRadius = CornerRadius(radius - line / 2f),
            style = stroke,
        )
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
 * The room under what is on a sheet: the system's bars and the camera's cutout at the window's foot, less the 8 dp the
 * sheet floats over the foot, and 10 dp more (the mock's 34 under its 24 dp home bar). A sheet's [SheetContent.body]
 * ends with it, or with as much under the last row of a list that scrolls, so its last row stands clear of the foot
 * when it is scrolled to the end.
 */
@Composable
public fun sheetFoot(): Dp =
    (SheetInsets.asPaddingValues().calculateBottomPadding() - SheetDims.Inset).coerceAtLeast(0.dp) + SheetDims.FootGap

/**
 * What a sheet keeps its words clear of: the system's bars and the camera's cutout, on whichever side they are. Not the
 * keyboard, which the host stands the sheet on.
 */
internal val SheetInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/** `.grab`: the one mark that says the sheet can be pulled down, 14 over what it shows. */
@Composable
private fun Grab(modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fg.copy(alpha = SheetDims.GRAB_INK)
    Box(modifier.size(SheetDims.GrabWidth, SheetDims.GrabHeight).background(ink, VelvetShapes.pill))
}

/**
 * A sheet's head with a picture: the [art] it is about (a poster, or a still when [wide]), its [title], a [line] under
 * it and, for something under way, how far in ([progress], 0 to 1) on Hanji's progress bar.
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
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = SheetDims.HeadPaddingSide)
            .padding(top = SheetDims.HeadPaddingTop, bottom = SheetDims.HeadPaddingTop),
        horizontalArrangement = Arrangement.spacedBy(SheetDims.HeadGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (art != null) {
            Image(
                art,
                contentDescription = null,
                // The surface stands behind a picture still on its way.
                modifier = Modifier.size(sheetHeadArtSize(wide)).clip(VelvetShapes.xs).background(colors.surface),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.weight(1f)) {
            BasicText(
                title,
                style = type.heading,
                color = { colors.fg },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            line?.let {
                BasicText(
                    it,
                    Modifier.padding(top = SheetDims.HeadLineGap),
                    style = type.sub,
                    color = { colors.fgDim },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            progress?.let {
                ProgressBar({ it }, Modifier.padding(top = SheetDims.HeadBarGap).width(SheetDims.HeadBarWidth))
            }
        }
    }
}

/** The size a [SheetHead] shows its picture at, a still when [wide] and a poster otherwise: decode it at this. */
public fun sheetHeadArtSize(wide: Boolean): DpSize {
    val (width, height) = if (wide) SheetDims.HeadStill else SheetDims.HeadPoster
    return DpSize(width, height)
}
