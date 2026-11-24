package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetHeading
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.SourceFilter
import codes.afk.velvet.feature.detail.SourceRowUi
import codes.afk.velvet.feature.detail.SourcesContent
import codes.afk.velvet.feature.detail.SourcesUi
import codes.afk.velvet.feature.detail.ui.SourceBadges
import codes.afk.velvet.feature.detail.ui.SourceSize
import codes.afk.velvet.feature.detail.ui.SourceStatusLine
import codes.afk.velvet.feature.detail.ui.sourcesLine
import kotlinx.collections.immutable.toImmutableList

/** What the sheet is about, so the page and its tests can tell whether it is up. */
internal const val SOURCES_SHEET = "sources"

// The mock's sources sheet. It is as tall as its list, up to the sheet's 652 dp, where the list scrolls.
private val FiltersPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 6.dp)
private val ListFoot = 30.dp
private val RowSide = 20.dp
private val RowPadding = 14.dp
private val PickMargin = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 6.dp)
private val PickPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 14.dp)
private val PickShape = RoundedCornerShape(16.dp)
private val EyebrowGap = 9.dp
private val SizeGap = 10.dp
private val LineGap = 8.dp
private val TryGap = 6.dp
private val WaitTop = 48.dp
private val WaitSize = 24.dp

/**
 * How the page raises its sources: a function that shows the sheet over everything, listing what [sources] holds as it
 * changes (the add-ons keep answering while it is up, and the sheet grows with its list). A row starts its release and
 * lowers the sheet.
 */
@Composable
internal fun rememberShowSources(sources: SourcesUi, actions: DetailActions): () -> Unit {
    val sheet = LocalSheet.current
    val current = rememberUpdatedState(sources)
    return remember(sheet, actions) {
        {
            // A list opens on All: what was chosen the last time it was up is not carried into this one.
            actions.onSourceFilter(SourceFilter.All)
            sheet?.show(
                SheetContent(
                    head = {
                        SheetHeading(
                            stringResource(R.string.detail_sources),
                            stringResource(R.string.detail_close),
                            line = sourcesLine(current.value),
                        )
                    },
                    body = {
                        SourcesBody({ current.value }, actions) { key ->
                            // The release is taken before the sheet goes: closing it hands the list back to Play.
                            actions.onChooseSource(key)
                            sheet.dismiss()
                        }
                    },
                    tag = SOURCES_SHEET,
                    onDismissed = { actions.onSourcesOf(null) },
                )
            )
        }
    }
}

@Composable
private fun SourcesBody(sources: () -> SourcesUi, actions: DetailActions, onChoose: (String) -> Unit) {
    when (val content = sources().content) {
        SourcesContent.Searching ->
            Box(
                Modifier.fillMaxWidth().padding(top = WaitTop, bottom = sheetFoot()),
                contentAlignment = Alignment.TopCenter,
            ) {
                Spinner(size = WaitSize, color = VelvetColors.fg2)
            }
        is SourcesContent.Found -> FoundList(content, actions, onChoose)
        is SourcesContent.NoneFound,
        is SourcesContent.Failed -> NothingLine(actions, Modifier.padding(FiltersPadding).padding(bottom = sheetFoot()))
    }
}

@Composable
private fun FoundList(found: SourcesContent.Found, actions: DetailActions, onChoose: (String) -> Unit) {
    val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + ListFoot
    Column(Modifier.fillMaxWidth()) {
        if (found.filters.isNotEmpty()) {
            val chosen = found.filters.indexOfFirst { it.selected }.coerceAtLeast(0)
            val segments =
                remember(found.filters) {
                    found.filters
                        .mapIndexed { index, filter -> Segment(index.toString(), filter.label, filter.count) }
                        .toImmutableList()
                }
            // On the sheet's own glass: a quiet fill on it, not frost of its own. Up to four that fit are segments;
            // more are a picker, whose list takes this sheet's place and gives it back.
            GlassSegments(
                segments,
                selected = chosen.toString(),
                onSelect = { actions.onSourceFilter(found.filters[it.toInt()].filter) },
                surface = SegmentsSurface.OnGlass,
                title = stringResource(R.string.detail_resolution),
                modifier = Modifier.padding(FiltersPadding).testTag("sources:filters"),
            )
        }
        // As tall as its rows, up to what the sheet leaves it; then it scrolls.
        LazyColumn(
            Modifier.weight(1f, fill = false).testTag("sources:list"),
            contentPadding = PaddingValues(bottom = foot),
        ) {
            itemsIndexed(found.rows, key = { _, row -> row.key }) { index, row ->
                val ruled = index > 0 && !found.rows[index - 1].isPick
                SourceRow(row, ruled) { onChoose(row.key) }
            }
            found.notices.forEach { notice ->
                item(key = notice) {
                    BasicText(
                        notice,
                        Modifier.padding(horizontal = RowSide, vertical = LineGap),
                        style = VelvetTheme.typography.sheetSubtitle,
                    )
                }
            }
        }
    }
}

/** `.src`: a release. The one Play picks stands in a card of its own at the top, said so in small capitals. */
@Composable
private fun SourceRow(row: SourceRowUi, ruled: Boolean, onClick: () -> Unit) {
    val frame =
        if (row.isPick) {
            Modifier.padding(PickMargin)
                .clip(PickShape)
                .background(VelvetColors.lift)
                .border(1.dp, VelvetColors.liftRim, PickShape)
                .rowPress(onClick)
                .padding(PickPadding)
        } else {
            Modifier.then(if (ruled) Modifier.ruleAbove() else Modifier)
                .rowPress(onClick)
                .padding(horizontal = RowSide, vertical = RowPadding)
        }
    Column(Modifier.fillMaxWidth().then(frame).testTag("source:${row.key}")) {
        if (row.isPick) {
            BasicText(
                stringResource(R.string.detail_play_picks).uppercase(),
                Modifier.padding(bottom = EyebrowGap),
                style = VelvetTheme.typography.smallEyebrow,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SizeGap), verticalAlignment = Alignment.CenterVertically) {
            SourceBadges(row.badges, Modifier.weight(1f))
            row.size?.let { SourceSize(it) }
        }
        row.name?.let {
            BasicText(
                it,
                Modifier.padding(top = LineGap),
                style = VelvetTheme.typography.releaseName,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        SourceStatusLine(row, Modifier.padding(top = LineGap))
    }
}

/** No add-on has it, or none answered: that, and Try again (the hero says the same under its actions). */
@Composable
internal fun NothingLine(actions: DetailActions, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography.resumeLine
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(TryGap)) {
        BasicText("${stringResource(R.string.detail_nobody_has_it)} ·", style = type)
        BasicText(
            stringResource(R.string.detail_try_again),
            Modifier.pressable(actions::onRetry).testTag("btn:retry"),
            style = type.copy(color = VelvetColors.fg, fontWeight = FontWeight.SemiBold),
        )
    }
}

/** `.src + .src::before`: a hairline over the row, 20 in from each side. */
private fun Modifier.ruleAbove(): Modifier = drawBehind {
    val inset = RowSide.toPx()
    drawLine(VelvetColors.rule, Offset(inset, 0f), Offset(size.width - inset, 0f), 1.dp.toPx())
}
