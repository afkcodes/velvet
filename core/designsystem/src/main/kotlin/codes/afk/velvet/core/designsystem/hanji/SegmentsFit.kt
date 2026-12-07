package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.runtime.Immutable
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetType
import kotlin.math.max

/** The least room beside a segment's word, where segments are squeezed into their width. */
private val TightestPadding = 6.dp

/** How the phone's segments are laid out in their room: their words in [label], at [measure]. */
@Immutable internal data class SegmentsFit(val label: TextStyle, val measure: SegmentsMeasure)

/**
 * How the phone's segments of [options] at [size] fit [room] (in pixels, the capsule's inset included): the first of
 * these that does, with the most room beside each word that fits, from the usual down to 6 dp: the usual words, each
 * segment at least a finger's 48 across; the smaller words, as wide; the smaller words with no least width (every
 * segment still 48 tall). Where none does, the tightest of them.
 */
internal fun Density.squeeze(
    options: List<String>,
    size: SegmentsSize,
    type: VelvetType,
    measurer: TextMeasurer,
    room: Int,
): SegmentsFit {
    val usual = SegmentsFit(size.label(type), size.phone)
    val smaller = size.smallerLabel(type)
    val smallerWords by lazy { words(options, smaller, measurer) }
    return roomiest(words(options, usual.label, measurer), usual, room)
        ?: roomiest(smallerWords, SegmentsFit(smaller, usual.measure), room)
        ?: roomiest(smallerWords, SegmentsFit(smaller, usual.measure.copy(least = 0.dp)), room)
        ?: SegmentsFit(smaller, usual.measure.copy(padding = TightestPadding, least = 0.dp))
}

/** [fit] with the most room beside its [words] that fits [room], from its own down to 6 dp, 1 dp at a time; or none. */
private fun Density.roomiest(words: List<Int>, fit: SegmentsFit, room: Int): SegmentsFit? =
    generateSequence(fit.measure) { it.copy(padding = it.padding - 1.dp).takeIf { m -> m.padding >= TightestPadding } }
        .firstOrNull { segmentsWidth(words, it) <= room }
        ?.let { fit.copy(measure = it) }

/** How wide each of [options] is in [style], in pixels, measured without composing them. */
internal fun Density.words(options: List<String>, style: TextStyle, measurer: TextMeasurer): List<Int> = options.map {
    measurer.measure(it, style, maxLines = 1, softWrap = false, density = this).size.width
}

/** How wide the phone's segments of [words] are laid out at [measure]: as the segments lay them, each word padded. */
internal fun Density.segmentsWidth(words: List<Int>, measure: SegmentsMeasure): Int {
    val beside = measure.padding.roundToPx() * 2
    val least = measure.least.roundToPx()
    return words.sumOf { max(it + beside, least) } + measure.inset.roundToPx() * 2
}

/**
 * Each segment's width when they fill [room]: its word's own (at least [least]) and an equal share of what the words
 * leave, the odd pixels to the first ones. Null where the words take all of it, and each is as wide as its word.
 */
internal fun sharedWidths(measurables: List<Measurable>, height: Int, least: Int, room: Int): IntArray? {
    val widths = IntArray(measurables.size) { max(measurables[it].maxIntrinsicWidth(height), least) }
    val left = room - widths.sum()
    if (widths.isEmpty() || left <= 0) return null
    val share = left / widths.size
    val odd = left % widths.size
    for (index in widths.indices) widths[index] += share + if (index < odd) 1 else 0
    return widths
}
