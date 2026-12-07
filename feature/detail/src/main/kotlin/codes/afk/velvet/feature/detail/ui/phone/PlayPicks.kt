package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
// 4
// under the eyebrow and its status 5 under that, 8 apart; the count and "sources ›" at the end, 2 apart.
private val RowTop = 16.dp
private val RowPadding = 12.dp
private val RowMin = 64.dp
private val RowGap = 12.dp
private val Lead = 40.dp
private val LeadGlyph = 22.dp
private val WhatTop = 4.dp
private val LineTop = 5.dp
private val LineGap = 8.dp
private val TrailGap = 2.dp
private val CountGap = 4.dp
private val Chevron = 18.dp

/**
 * `.pt-rel`, "Play picks": one row right under Play that says what Play will play ("2160p · Dolby Vision · Atmos",
 * ready, "REMUX 74.6 GB") and, at its end, how many sources were found ("7 sources ›"); a tap raises the sources
 * ([onOpen]). While the add-ons are asked it says so; when none has the title, that.
 */
@Composable
internal fun PlayPicks(sources: SourcesUi, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val found = sources.content as? SourcesContent.Found
    val pick = found?.rows?.let { rows -> rows.firstOrNull { it.isPick } ?: rows.firstOrNull() }
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = PageSide, end = PageSide, top = RowTop)
            .hairlines(colors.line)
            .rowPress(onOpen, contentDescription = stringResource(UiR.string.sources_title))
            .heightIn(min = RowMin)
            .padding(vertical = RowPadding)
            .testTag("btn:sources"),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Lead).background(colors.surface2, VelvetShapes.xs), contentAlignment = Alignment.Center) {
            VelvetIcon(VelvetGlyph.Layers, null, Modifier.size(LeadGlyph), tint = colors.fg)
        }
        Column(Modifier.weight(1f)) {
            BasicText(
                stringResource(R.string.detail_play_picks).uppercase(),
                style = VelvetTheme.type.smallEyebrow,
                color = { colors.fgDim },
                maxLines = 1,
            )
            BasicText(
                pickWhat(sources, pick),
                Modifier.padding(top = WhatTop),
                style = VelvetTheme.type.release,
                color = { colors.fg },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            pick?.let { PickLine(it, Modifier.padding(top = LineTop)) }
        }
        found?.let { SourcesCount(it.found) }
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

/** `.line`: whether it is ready, how it was made ("REMUX") and its size in DM Mono. */
@Composable
private fun PickLine(pick: SourceRowUi, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(LineGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when (pick.status) {
            SourceStatus.Ready -> StatusPill(stringResource(UiR.string.sources_ready), Status.Ready)
            SourceStatus.NotCached ->
                StatusPill(stringResource(UiR.string.sources_not_cached), Status.Waiting, icon = VelvetGlyph.Hourglass)
            SourceStatus.Unknown -> Unit
        }
        pick.made?.let { BasicText(it, style = type.sub, color = { colors.fgDim }, maxLines = 1) }
        pick.size?.let { size ->
            Row {
                BasicText(size.value, Modifier.alignByBaseline(), style = type.mono, color = { colors.fg })
                BasicText(" ${size.unit}", Modifier.alignByBaseline(), style = type.mono, color = { colors.fgDim })
            }
        }
    }
}

/** `.trail`: how many sources were found, in DM Mono, then "sources" and a chevron, in the accent's words. */
@Composable
private fun SourcesCount(count: Int) {
    val ink = VelvetTheme.colors.accentText
    val type = VelvetTheme.type
    Row(horizontalArrangement = Arrangement.spacedBy(TrailGap), verticalAlignment = Alignment.CenterVertically) {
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
