package codes.afk.velvet.core.ui.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.component.scrollFade
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.hanji.PickerSheet
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.hanji.SegmentsSize
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.R
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The sources sheet (`phone-upright`'s sheet frame): its words 20 in; the filters right over the first row (the mock's
// 2 dp, and 2 more: they are laid out 48 dp tall for a finger, 4 dp past their drawing at each edge); each release 14
// over and 15 under its words, a hairline at its foot (`.src`).
private val Side = 20.dp
private val RowTop = 14.dp
private val RowFoot = 15.dp
private val NameGap = 7.dp
private val StatusGap = 9.dp
private val NoticeGap = 8.dp
private val TryGap = 6.dp
private val WaitTop = 48.dp
private val WaitSize = 24.dp
private val SheetGaps = SourceGaps(name = NameGap, status = StatusGap)

/** Where [SourcesBody] stands on its sheet, which its head and its foot decide. */
public class SourcesPlace(
    /** Over the filters, under the sheet's head. */
    public val top: Dp,
    /** Under the last row, when the list is scrolled to its end. */
    public val foot: Dp,
    /** Whether the list fades at an edge it can still be scrolled past, as the player's panels do. */
    public val fades: Boolean = false,
)

/**
 * What is on a sheet of sources under its head, on the phone: the spinner while the add-ons are asked; the resolutions
 * and the releases, each of which is chosen by its row's key ([onChoose]); or that no add-on has it, with Try again
 * ([onRetry]).
 */
@Composable
public fun SourcesBody(
    content: SourcesContent,
    place: SourcesPlace,
    onFilter: (SourceFilter) -> Unit,
    onRetry: () -> Unit,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    when (content) {
        SourcesContent.Searching ->
            Box(
                modifier.fillMaxWidth().padding(top = WaitTop, bottom = sheetFoot()).testTag("sources:searching"),
                contentAlignment = Alignment.TopCenter,
            ) {
                Spinner(size = WaitSize, color = VelvetTheme.colors.fgDim)
            }
        is SourcesContent.Found -> FoundList(content, place, onFilter, onChoose, modifier)
        is SourcesContent.NoneFound,
        is SourcesContent.Failed ->
            NothingLine(
                onRetry,
                modifier.padding(start = Side, end = Side, top = place.top).padding(bottom = sheetFoot()),
            )
    }
}

@Composable
private fun FoundList(
    found: SourcesContent.Found,
    place: SourcesPlace,
    onFilter: (SourceFilter) -> Unit,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val inks = rememberSheetInks()
    val line = VelvetTheme.colors.line
    Column(modifier.fillMaxWidth()) {
        if (found.filters.isNotEmpty()) {
            SourceFilters(
                found.filters,
                onFilter,
                Modifier.padding(top = place.top).testTag("sources:filters"),
            )
        }
        // As tall as its rows, up to what the sheet leaves it; then it scrolls.
        LazyColumn(
            Modifier.weight(1f, fill = false)
                .then(if (place.fades) Modifier.scrollFade(list) else Modifier)
                .testTag("sources:list"),
            list,
            contentPadding = PaddingValues(start = Side, end = Side, bottom = place.foot),
        ) {
            items(found.rows, key = { it.key }, contentType = { "source" }) { row ->
                SourceWords(
                    row,
                    inks,
                    SheetGaps,
                    Modifier.fillMaxWidth()
                        .semantics { if (row.isPlaying) selected = true }
                        .hairlineUnder(line)
                        .rowPress({ onChoose(row.key) })
                        .padding(top = RowTop, bottom = RowFoot)
                        .testTag("source:${row.key}"),
                )
            }
            items(found.notices, key = { it }, contentType = { "notice" }) { notice ->
                BasicText(
                    notice,
                    Modifier.padding(vertical = NoticeGap),
                    style = VelvetTheme.type.sub,
                    color = inks.dim,
                )
            }
        }
    }
}

/**
 * The resolutions ("All", "4K"), Hanji's small segmented choice across the sheet's words (20 in at each side), the one
 * shown on the accent's tint. How many each holds is said, not shown: a screen reader hears "4K, 4 sources", and the
 * picker's sheet lists it. It never scrolls: where the segments do not fit, they are the picker.
 */
@Composable
private fun SourceFilters(
    filters: ImmutableList<SourceFilterUi>,
    onFilter: (SourceFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val labels = remember(filters) { filters.map { it.label }.toImmutableList() }
    val counts =
        remember(filters, resources) {
            filters.map { resources.getQuantityString(R.plurals.sources_count, it.count, it.count) }.toImmutableList()
        }
    val descriptions = remember(labels, counts) { labels.zip(counts) { l, c -> "$l, $c" }.toImmutableList() }
    val chosen = filters.indexOfFirst { it.selected }.coerceAtLeast(0)
    SegmentedChoice(
        labels,
        chosen,
        { onFilter(filters[it].filter) },
        modifier.padding(horizontal = Side),
        size = SegmentsSize.Small,
        orPicker = PickerSheet(stringResource(R.string.sources_quality), counts),
        fillWidth = true,
        descriptions = descriptions,
    )
}

/** No add-on has it, or none answered: that, and Try again. */
@Composable
public fun NothingLine(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(TryGap)) {
        BasicText("${stringResource(R.string.sources_nobody_has_it)} ·", style = type.sub, color = { colors.fgDim })
        BasicText(
            stringResource(R.string.sources_try_again),
            Modifier.pressable(onRetry).testTag("btn:retry"),
            style = type.notice,
            color = { colors.fg },
        )
    }
}

/** `.src`'s hairline at its foot (`box-shadow: inset 0 -1px 0 var(--line)`), across the row. */
internal fun Modifier.hairlineUnder(color: Color): Modifier = drawBehind {
    val y = size.height - 0.5.dp.toPx()
    drawLine(color, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
}
