package codes.afk.velvet.core.designsystem.component

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/**
 * The sheet itself: frost from the top, rounded at the top (its bottom corners stand below the screen), moved by the
 * state's progress in a layer's block. Its glass redraws as it moves over the pages.
 *
 * It is as tall as what is on it, at most [tallest] on screen. When what is on it changes height while it is up (a list
 * of sources filling in) it grows or shrinks on [Feels.Sheet], the sheet rising, rather than jumping.
 */
@Composable
internal fun SheetSurface(
    state: SheetState,
    content: SheetContent,
    backdrop: Backdrop?,
    tallest: Dp,
    modifier: Modifier = Modifier,
) {
    val body = content.body
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(max = tallest + SheetDims.Radius)
            .offset(y = SheetDims.Radius)
            .graphicsLayer { translationY = (1f - state.progress.value) * size.height }
            .frostGlass(backdrop, SheetDims.Radius, tracks = { state.progress.value }, style = GlassStyle.Sheet)
            .animateContentSize(Feels.Sheet.spec(IntSize.VisibilityThreshold))
            .padding(top = SheetDims.PaddingTop, bottom = SheetDims.Radius)
            .testTag("sheet")
    ) {
        Grab(Modifier.align(Alignment.CenterHorizontally))
        content.head?.invoke()
        if (body != null) {
            // What is left under the head, which the body wraps: a list in it scrolls once it is taller.
            Box(Modifier.fillMaxWidth().weight(1f, fill = false)) { body() }
        } else {
            SheetActions(content.actions, state::act)
            Spacer(Modifier.height(sheetFoot()))
        }
    }
}

/**
 * The room under what is on a sheet: the system's navigation and 10 dp more (the mock's 34 under its 24 dp home bar). A
 * sheet's [SheetContent.body] ends with it, or with as much under the last row of a list that scrolls.
 */
@Composable
public fun sheetFoot(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + SheetDims.FootGap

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

/** The actions in one rounded group, a hairline between rows from where the words start. */
@Composable
private fun SheetActions(actions: ImmutableList<SheetAction>, onAction: (SheetAction) -> Unit) {
    val shape = RoundedCornerShape(SheetDims.GroupRadius)
    Column(
        Modifier.padding(horizontal = SheetDims.GroupSide)
            .padding(top = SheetDims.GroupTop)
            .clip(shape)
            .background(SheetDims.GroupFill)
            .border(1.dp, SheetDims.GroupRim, shape)
    ) {
        actions.forEachIndexed { index, action -> SheetRow(action, ruled = index > 0, onClick = { onAction(action) }) }
    }
}

@Composable
private fun SheetRow(action: SheetAction, ruled: Boolean, onClick: () -> Unit) {
    val type = VelvetTheme.typography
    Row(
        Modifier.fillMaxWidth()
            .height(SheetDims.RowHeight)
            .then(if (ruled) Modifier.rule() else Modifier)
            .rowPress(onClick, contentDescription = action.label)
            .padding(horizontal = SheetDims.RowPadding)
            .testTag("sheet:action:${action.label}"),
        horizontalArrangement = Arrangement.spacedBy(SheetDims.RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowGlyph(action)
        BasicText(
            action.label,
            Modifier.weight(1f),
            style = type.sheetAction,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        action.value?.let { BasicText(it, style = type.sheetValue, maxLines = 1) }
    }
}

/**
 * An action's glyph. Remix's line at rest, as the mock draws every row, even for an icon that is a fact elsewhere (Mark
 * watched's check is solid on a watched episode but a line here); the primary row (Play, a solid transport glyph) keeps
 * its fill.
 */
@Composable
private fun RowGlyph(action: SheetAction) {
    val tint = if (action.primary) VelvetColors.fg else VelvetColors.fg2
    val colorFilter = remember(tint) { ColorFilter.tint(tint) }
    Image(
        imageVector = if (action.primary) action.icon.activeVector else action.icon.restVector,
        contentDescription = null,
        modifier = Modifier.size(SheetDims.RowIcon),
        colorFilter = colorFilter,
    )
}

/** The hairline over a row, from where its words start. */
private fun Modifier.rule(): Modifier = drawBehind {
    drawLine(SheetDims.RowRule, Offset(SheetDims.RowRuleStart.toPx(), 0f), Offset(size.width, 0f), 1.dp.toPx())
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

/** Reports the height the sheet is laid out at, in pixels. */
internal fun Modifier.onHeight(report: (Float) -> Unit): Modifier = onSizeChanged { report(it.height.toFloat()) }
