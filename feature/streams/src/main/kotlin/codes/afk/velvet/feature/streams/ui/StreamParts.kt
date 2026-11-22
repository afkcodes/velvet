package codes.afk.velvet.feature.streams.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.streams.R
import codes.afk.velvet.feature.streams.ReleaseStatus
import codes.afk.velvet.feature.streams.SizeUi
import codes.afk.velvet.feature.streams.StreamRowUi
import kotlinx.collections.immutable.ImmutableList

private val StatusDotSize = 7.dp
private val BadgeFill = Color.White.copy(alpha = 0.10f)

/**
 * What one release says about itself: its name, the add-on's lines, the Search API's badges and where it comes from.
 */
@Composable
internal fun ReleaseText(row: StreamRowUi, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs)) {
        row.status?.let { StatusDot(it) }
        BasicText(row.title, style = typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        row.lines.forEach { line ->
            BasicText(line, style = typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (row.badges.isNotEmpty()) Badges(row.badges, Modifier.padding(top = VelvetSpacing.xs))
        row.source?.let { BasicText(it, style = typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

/** A dot that says whether a release is ready (green) or must be downloaded first (amber), with its word beside it. */
@Composable
private fun StatusDot(status: ReleaseStatus) {
    val (color, label) =
        when (status) {
            ReleaseStatus.Ready -> VelvetColors.ready to stringResource(R.string.streams_ready)
            ReleaseStatus.NotCached -> VelvetColors.warn to stringResource(R.string.streams_not_cached)
        }
    Row(
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xs + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.size(StatusDotSize).background(color, VelvetShapes.circle))
        BasicText(label, style = VelvetTheme.typography.label.copy(color = color))
    }
}

@OptIn(ExperimentalLayoutApi::class) // FlowRow: badges wrap onto a second line instead of clipping
@Composable
private fun Badges(badges: ImmutableList<String>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xs + 2.dp),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs + 2.dp),
    ) {
        badges.forEach { badge ->
            BasicText(
                badge,
                modifier =
                    Modifier.background(BadgeFill, VelvetShapes.badge).padding(horizontal = 6.dp, vertical = 3.dp),
                style = VelvetTheme.typography.dataSmall,
            )
        }
    }
}

/** "9.8 GB": the number leads, the unit is smaller and dimmer (DESIGN.md, "Type"). */
@Composable
internal fun SizeLabel(size: SizeUi, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    BasicText(
        buildAnnotatedString {
            append(size.value)
            withStyle(typography.unit) { append(" ${size.unit}") }
        },
        modifier,
        style = typography.dataLarge,
        maxLines = 1,
    )
}

/** Placeholders where releases will be while no add-on has answered; nothing moves. */
@Composable
internal fun SkeletonRows(count: Int, rowHeight: Dp, modifier: Modifier = Modifier) {
    val loading = stringResource(R.string.streams_loading)
    Column(
        modifier.semantics { contentDescription = loading },
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
    ) {
        repeat(count) {
            Spacer(Modifier.fillMaxWidth().height(rowHeight).background(VelvetColors.s2, VelvetShapes.card))
        }
    }
}

/** The add-ons that did not answer, one line each, each with a small amber dot. */
@Composable
internal fun Notices(lines: ImmutableList<String>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
        lines.forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(StatusDotSize).background(VelvetColors.warn, VelvetShapes.circle))
                BasicText(line, style = VelvetTheme.typography.body)
            }
        }
    }
}

/** What to say when there is nothing to choose from, and (below it, supplied by the caller) what to do about it. */
@Composable
internal fun StateMessage(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    val typography = VelvetTheme.typography
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        BasicText(title, style = typography.displaySmall)
        BasicText(body, style = typography.body)
        action()
    }
}
