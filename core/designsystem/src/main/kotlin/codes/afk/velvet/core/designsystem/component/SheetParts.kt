package codes.afk.velvet.core.designsystem.component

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/**
 * The sheet itself: frost from the top, rounded at the top (its bottom corners stand below the screen), moved by the
 * state's progress in a layer's block. Its glass redraws as it moves over the pages.
 */
@Composable
internal fun SheetSurface(
    state: SheetState,
    content: SheetContent,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val body = content.body
    Column(
        modifier
            .fillMaxWidth()
            .then(content.height?.let { Modifier.height(it + SheetDims.Radius) } ?: Modifier)
            .offset(y = SheetDims.Radius)
            .graphicsLayer { translationY = (1f - state.progress.value) * size.height }
            .frostGlass(backdrop, SheetDims.Radius, tracks = { state.progress.value }, style = GlassStyle.Sheet)
            .padding(top = SheetDims.PaddingTop, bottom = SheetDims.Radius)
            .testTag("sheet")
    ) {
        Grab(Modifier.align(Alignment.CenterHorizontally))
        content.head?.invoke()
        if (body != null) {
            Box(Modifier.fillMaxWidth().then(if (content.height != null) Modifier.weight(1f) else Modifier)) { body() }
        } else {
            SheetActions(content.actions, state::act)
            Spacer(
                Modifier.height(
                    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + SheetDims.FootGap
                )
            )
        }
    }
}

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
        VelvetIcon(
            action.icon,
            contentDescription = null,
            modifier = Modifier.size(SheetDims.RowIcon),
            active = action.primary,
            tint = if (action.primary) VelvetColors.fg else VelvetColors.fg2,
        )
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
            val (width, height) = if (wide) SheetDims.HeadStill else SheetDims.HeadPoster
            val shape = RoundedCornerShape(SheetDims.HeadArtRadius)
            Image(
                art,
                contentDescription = null,
                modifier = Modifier.size(width, height).clip(shape).border(.5.dp, SheetDims.HeadArtRim, shape),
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
