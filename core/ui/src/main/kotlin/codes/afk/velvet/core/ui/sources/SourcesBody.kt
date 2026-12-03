package codes.afk.velvet.core.ui.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SheetInk
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.component.scrollFade
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.R
import kotlinx.collections.immutable.toImmutableList

// The mock's sources sheet. It is as tall as its list, up to the sheet's 652 dp, where the list scrolls.
private val FiltersSide = 20.dp
private val FiltersFoot = 6.dp
private val RowSide = 20.dp
private val RowPadding = 14.dp
private val CardMargin = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 6.dp)
private val CardPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 14.dp)
private val CardShape = RoundedCornerShape(16.dp)
private val EyebrowGap = 9.dp
private val LineGap = 8.dp
private val TryGap = 6.dp
private val WaitTop = 48.dp
private val WaitSize = 24.dp
private const val NAME_LINES = 2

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
                Spinner(size = WaitSize, color = VelvetColors.fg2)
            }
        is SourcesContent.Found -> FoundList(content, place, onFilter, onChoose, modifier)
        is SourcesContent.NoneFound,
        is SourcesContent.Failed ->
            NothingLine(onRetry, modifier.padding(filtersPadding(place)).padding(bottom = sheetFoot()))
    }
}

private fun filtersPadding(place: SourcesPlace) =
    PaddingValues(start = FiltersSide, end = FiltersSide, top = place.top, bottom = FiltersFoot)

@Composable
private fun FoundList(
    found: SourcesContent.Found,
    place: SourcesPlace,
    onFilter: (SourceFilter) -> Unit,
    onChoose: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    Column(modifier.fillMaxWidth()) {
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
                onSelect = { onFilter(found.filters[it.toInt()].filter) },
                surface = SegmentsSurface.OnGlass,
                title = stringResource(R.string.sources_resolution),
                modifier = Modifier.padding(filtersPadding(place)).testTag("sources:filters"),
            )
        }
        // As tall as its rows, up to what the sheet leaves it; then it scrolls.
        LazyColumn(
            Modifier.weight(1f, fill = false)
                .then(if (place.fades) Modifier.scrollFade(list) else Modifier)
                .testTag("sources:list"),
            list,
            contentPadding = PaddingValues(bottom = place.foot),
        ) {
            itemsIndexed(found.rows, key = { _, row -> row.key }, contentType = { _, row -> row.card != null }) {
                index,
                row ->
                val ruled = index > 0 && found.rows[index - 1].card == null
                SourceRow(row, ruled) { onChoose(row.key) }
            }
            found.notices.forEach { notice ->
                item(key = notice) {
                    BasicText(
                        notice,
                        Modifier.padding(horizontal = RowSide, vertical = LineGap),
                        style = VelvetTheme.typography.sheetSubtitle.copy(color = SheetInk.quiet),
                    )
                }
            }
        }
    }
}

/** `.src`: a release. The one the list is about stands in a card of its own, said so in small capitals. */
@Composable
private fun SourceRow(row: SourceRowUi, ruled: Boolean, onClick: () -> Unit) {
    val frame =
        if (row.card != null) {
            Modifier.padding(CardMargin)
                .clip(CardShape)
                .background(VelvetColors.lift)
                .border(1.dp, VelvetColors.liftRim, CardShape)
                .rowPress(onClick)
                .padding(CardPadding)
        } else {
            Modifier.then(if (ruled) Modifier.ruleAbove() else Modifier)
                .rowPress(onClick)
                .padding(horizontal = RowSide, vertical = RowPadding)
        }
    Column(
        Modifier.fillMaxWidth()
            .semantics { if (row.isPlaying) selected = true }
            .then(frame)
            .testTag("source:${row.key}")
    ) {
        row.card?.let { SourceEyebrow(it, Modifier.padding(bottom = EyebrowGap)) }
        SourceFacts(row)
        SourceName(row, NAME_LINES, Modifier.padding(top = LineGap))
        SourceStatusLine(row, Modifier.padding(top = LineGap))
    }
}

/** No add-on has it, or none answered: that, and Try again. */
@Composable
public fun NothingLine(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography.resumeLine
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(TryGap)) {
        BasicText("${stringResource(R.string.sources_nobody_has_it)} ·", style = type)
        BasicText(
            stringResource(R.string.sources_try_again),
            Modifier.pressable(onRetry).testTag("btn:retry"),
            style = type.copy(color = VelvetColors.fg, fontWeight = FontWeight.SemiBold),
        )
    }
}

/** `.src + .src::before`: a hairline over the row, 20 in from each side. */
private fun Modifier.ruleAbove(): Modifier = drawBehind {
    val inset = RowSide.toPx()
    drawLine(VelvetColors.rule, Offset(inset, 0f), Offset(size.width - inset, 0f), 1.dp.toPx())
}
