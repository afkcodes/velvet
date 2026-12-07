package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.hanji.StatusPill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.sources.SourceRowUi
import codes.afk.velvet.core.ui.sources.SourceStatus
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.SourcesUi
import codes.afk.velvet.feature.detail.R

// The phone title mock's `.pt-rel`: 16 under what Play plays, 20 in, hairlines over and under it, 12 over and under its
// words and at least 64 tall; a 40 dp lead of the surface with the layers glyph; the words 12 from it, what Play picks
// 4 under the eyebrow and its status 5 under that, 8 apart; the count and "sources ›" at the end, 2 apart. Where the
// count does not fit beside the words (large type), it is 8 under them.
private val RowTop = 16.dp
private val RowPadding = 12.dp
private val RowMin = 64.dp
private val RowGap = 12.dp
private val Lead = 40.dp
private val LeadGlyph = 22.dp
private val WhatTop = 4.dp
private val LineTop = 5.dp
private val LineGap = 8.dp
private val LineLead = 4.dp
private val TrailGap = 2.dp
private val TrailTop = 8.dp
private val CountGap = 4.dp
private val Chevron = 18.dp

/**
 * `.pt-rel`, "Play picks": one row right under Play that says what Play will play ("2160p · Dolby Vision · Atmos",
 * ready, "REMUX 74.6 GB") and, at its end, how many sources were found ("7 sources ›"); a tap anywhere on it raises the
 * sources ([onOpen]). While the add-ons are asked it says so; when none has the title, that.
 *
 * Nothing in it is cut short ([PicksRow]): what Play picks wraps on whole words, its status, how it was made and its
 * size wrap as whole pieces, and the count goes under them all when it does not fit beside them.
 */
@Composable
internal fun PlayPicks(sources: SourcesUi, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val found = sources.content as? SourcesContent.Found
    val pick = found?.rows?.let { rows -> rows.firstOrNull { it.isPick } ?: rows.firstOrNull() }
    Layout(
        content = {
            Box(
                Modifier.layoutId(LEAD).size(Lead).background(colors.surface2, VelvetShapes.xs),
                contentAlignment = Alignment.Center,
            ) {
                VelvetIcon(VelvetGlyph.Layers, null, Modifier.size(LeadGlyph), tint = colors.fg)
            }
            Column(Modifier.layoutId(WORDS)) {
                BasicText(
                    stringResource(R.string.detail_play_picks).uppercase(),
                    style = VelvetTheme.type.smallEyebrow,
                    color = { colors.fgDim },
                )
                BasicText(
                    pickWhat(sources, pick),
                    Modifier.padding(top = WhatTop),
                    style = VelvetTheme.type.release,
                    color = { colors.fg },
                )
                pick?.let { PickLine(it, Modifier.padding(top = LineTop)) }
            }
            found?.let { SourcesCount(it.found, Modifier.layoutId(TRAIL)) }
        },
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = PageSide, end = PageSide, top = RowTop)
                .hairlines(colors.line)
                .rowPress(onOpen, contentDescription = stringResource(UiR.string.sources_title))
                .heightIn(min = RowMin)
                .padding(vertical = RowPadding)
                .testTag("btn:sources"),
        measurePolicy = PicksRow,
    )
}

private const val LEAD = "lead"
private const val WORDS = "words"
private const val TRAIL = "trail"

/**
 * Lays out [PlayPicks]: the lead, then the words as wide as there is room for, and the count at the far end when the
 * words fit beside it unwrapped, as the mock draws them; otherwise the words take the whole width and the count goes
 * under them, at their start. Each is in the middle of the row's height. The whole row is the count's target, so it
 * takes a finger wherever the count is.
 */
private object PicksRow : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val gap = RowGap.roundToPx()
        val lead = measurables.first { it.layoutId == LEAD }.measure(Constraints())
        val room = (width - lead.width - gap).coerceAtLeast(0)
        val trail = measurables.find { it.layoutId == TRAIL }?.measure(Constraints(maxWidth = room))
        val toMeasure = measurables.first { it.layoutId == WORDS }
        val beside = trail?.takeIf { toMeasure.maxIntrinsicWidth(Constraints.Infinity) + gap + it.width <= room }
        val words = toMeasure.measure(Constraints(maxWidth = room - (beside?.let { it.width + gap } ?: 0)))
        val under = trail?.takeIf { beside == null }
        val trailTop = TrailTop.roundToPx()
        val stack = words.height + (under?.let { trailTop + it.height } ?: 0)
        val tallest = maxOf(lead.height, stack, beside?.height ?: 0)
        val height = tallest.coerceIn(constraints.minHeight, constraints.maxHeight)
        val x = lead.width + gap
        // In the middle as a row puts it, rounding the same way, so the row is drawn where it was.
        val middle = { tall: Int -> Alignment.CenterVertically.align(tall, height) }
        return layout(width, height) {
            lead.placeRelative(0, middle(lead.height))
            val top = middle(stack)
            words.placeRelative(x, top)
            beside?.placeRelative(width - beside.width, middle(beside.height))
            under?.placeRelative(x, top + words.height + trailTop)
        }
    }
}

/** What Play picks in words, or what the list is doing while there is none. */
@Composable
private fun pickWhat(sources: SourcesUi, pick: SourceRowUi?): String =
    when {
        pick != null -> pick.pickLine.ifEmpty { pick.badges }.joinToString(" · ").ifEmpty { pick.via }
        sources.content == SourcesContent.Searching -> stringResource(R.string.detail_looking_for_sources)
        else -> stringResource(UiR.string.sources_nobody_has_it)
    }

/**
 * `.line`: whether it is ready, how it was made ("REMUX") and its size in DM Mono, 8 apart; when they do not fit on one
 * line they wrap as whole pieces, the size never split from its unit.
 */
@Composable
private fun PickLine(pick: SourceRowUi, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(LineGap),
        verticalArrangement = Arrangement.spacedBy(LineLead),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        when (pick.status) {
            SourceStatus.Ready -> StatusPill(stringResource(UiR.string.sources_ready), Status.Ready)
            SourceStatus.NotCached ->
                StatusPill(stringResource(UiR.string.sources_not_cached), Status.Waiting, icon = VelvetGlyph.Hourglass)
            SourceStatus.Unknown -> Unit
        }
        pick.made?.let { BasicText(it, style = type.sub, color = { colors.fgDim }) }
        pick.size?.let { size ->
            Row(Modifier.testTag("picks:size")) {
                BasicText(
                    size.value,
                    Modifier.alignByBaseline(),
                    style = type.mono,
                    color = { colors.fg },
                    softWrap = false,
                )
                BasicText(
                    " ${size.unit}",
                    Modifier.alignByBaseline(),
                    style = type.mono,
                    color = { colors.fgDim },
                    softWrap = false,
                )
            }
        }
    }
}

/** `.trail`: how many sources were found, in DM Mono, then "sources" and a chevron, in the accent's words. */
@Composable
private fun SourcesCount(count: Int, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.accentText
    val type = VelvetTheme.type
    Row(
        modifier.testTag("picks:count"),
        horizontalArrangement = Arrangement.spacedBy(TrailGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            count.toString(),
            Modifier.padding(end = CountGap),
            style = type.number,
            color = { ink },
            maxLines = 1,
        )
        BasicText(pluralStringResource(R.plurals.detail_sources, count), style = type.action, color = { ink })
        VelvetIcon(VelvetGlyph.ChevronRight, null, Modifier.size(Chevron), tint = ink)
    }
}
