package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

private val BarInset = 10.dp
private val BarThickness = 3.dp
private val TickSize = 22.dp
private val TickGlyph = 13.dp
private val TickInset = 8.dp

/**
 * How far into a video the user is, drawn over the bottom of a still: 3 dp, white on white 28 %, 10 dp from the edges.
 * [fraction] is 0 to 1; at 0 nothing is drawn.
 */
@Composable
public fun BoxScope.StillProgress(fraction: Float, modifier: Modifier = Modifier) {
    if (fraction <= 0f) return
    Box(
        modifier
            .align(Alignment.BottomCenter)
            .padding(horizontal = BarInset, vertical = BarInset)
            .fillMaxWidth()
            .height(BarThickness)
            .clip(VelvetShapes.pill)
            .background(VelvetColors.track)
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceIn(0f, 1f)).background(VelvetColors.action))
    }
}

/** The mark of a watched episode or title: a white circle with a page-coloured check, at the top right of a still. */
@Composable
public fun BoxScope.WatchedTick(modifier: Modifier = Modifier) {
    Box(
        modifier
            .align(Alignment.TopEnd)
            .padding(TickInset)
            .size(TickSize)
            .background(VelvetColors.action, VelvetShapes.circle),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(
            PhosphorIcon.Check,
            contentDescription = null,
            modifier = Modifier.size(TickGlyph),
            tint = VelvetColors.onAction,
        )
    }
}

/** What goes under a still: the [title] (600) and a [meta] line ("S3 · E4 · 18 min left") in secondary text. */
@Composable
public fun CardCaption(title: String, meta: String?, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier.padding(top = 10.dp)) {
        BasicText(title, style = typography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (!meta.isNullOrEmpty()) {
            BasicText(
                meta,
                modifier = Modifier.padding(top = 3.dp),
                style = typography.meta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
