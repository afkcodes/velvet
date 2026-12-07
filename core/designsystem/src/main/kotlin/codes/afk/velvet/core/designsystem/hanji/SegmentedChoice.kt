package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeMeasureScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.VelvetType
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList

/**
 * The chosen segment's fill travels on Hanji's snappy spring, settled (damping 28, stiffness 380: no overshoot here).
 */
private const val TRAVEL_DAMPING = 1f
private const val TRAVEL_STIFFNESS = 380f

/** More options than this are never segments where there is a picker: a segmented choice is for a few short ones. */
private const val MOST_SEGMENTS = 4

/** How many words squeezed segments keep measured: six resolutions, in their usual type and the smaller one. */
private const val MEASURED_WORDS = 12

/** The least room beside a segment's word, where segments are squeezed into their width. */
private val TightestPadding = 6.dp

/**
 * Hanji's segmented choice on the phone (`.hj-seg`): a few [options] in a capsule of the surface with a hairline, the
 * [chosen] one on the accent's soft tint with its word in the accent's `-text` ink, the others dim. One fill travels
 * between choices while drawing. A tap chooses ([onChoose]) and presses the segment as a tab does.
 *
 * It is drawn at the phone's height for [size] (46 dp, or 40 for [SegmentsSize.Small]) and laid out at least
 * [MinimumTouchTarget] tall with the capsule in its middle: every segment takes a finger across that whole height and
 * at least as wide, however it is drawn, and nothing beside it can take a touch meant for it.
 *
 * Each segment is as wide as its word. With [fillWidth] the segments take the whole width they are given: each its
 * word's width and an equal share of what the words leave, its word in its middle (the sources' resolutions across
 * their sheet). Without [orPicker] they are then always segments, however many: where their words need more than that
 * width (six resolutions at a large font), the room beside each word narrows from its usual down to 6 dp; then the
 * words take the smaller type; and only then may a narrow segment be less than 48 dp across, every one still 48 tall.
 * [descriptions], one for each option, are what a screen reader says of a segment in place of its word ("4K, 4 sources"
 * where it shows "4K").
 *
 * Given [orPicker] it never scrolls: up to four options whose segments fit the room it is given, at the current width
 * and font scale, are segments; more, or a room too small, and it is the [PickerPill] that raises them on the sheet
 * [orPicker] describes. The switch is measured as it is laid out. Without either, it is always segments, for a choice
 * its caller knows will fit (All / Movies / Series).
 */
@Composable
public fun SegmentedChoice(
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: SegmentsSize = SegmentsSize.Regular,
    orPicker: PickerSheet? = null,
    fillWidth: Boolean = false,
    descriptions: ImmutableList<String>? = null,
) {
    val look = PhoneLook(size, fillWidth, descriptions)
    when {
        orPicker != null -> SegmentsOrPicker(options, chosen, onChoose, look, orPicker, modifier)
        fillWidth -> SqueezedSegments(options, chosen, onChoose, look, modifier)
        else -> PhoneSegments(options, chosen, onChoose, look, look.usualFit(VelvetTheme.type), modifier)
    }
}

/** How the phone's segments are drawn and said: at [size], filling their width or not, with [descriptions] or not. */
@Immutable
private data class PhoneLook(
    val size: SegmentsSize,
    val fillWidth: Boolean,
    val descriptions: ImmutableList<String>?,
) {
    /** Its usual words and measures. */
    fun usualFit(type: VelvetType): SegmentsFit = SegmentsFit(size.label(type), size.phone)
}

/** How the phone's segments are laid out in their room: their words in [label], at [measure]. */
@Immutable private data class SegmentsFit(val label: TextStyle, val measure: SegmentsMeasure)

/**
 * The same on TV, at the TV mocks' measures: each segment takes D-pad focus (Left and Right move along, OK chooses with
 * [onChoose]). Focus is the one TV treatment for a control (ADR 0020, amended 2026-12-07): the segment grows a little
 * and fills with the exact accent, its word in the scheme's `onAccentFocus`; the chosen one keeps its tint while focus
 * is elsewhere. Focus coming into it lands on the chosen segment.
 */
@Composable
public fun TvSegmentedChoice(
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: SegmentsSize = SegmentsSize.Regular,
) {
    val colors = VelvetTheme.colors
    val chosenSegment = remember { FocusRequester() }
    // Asking for the chosen segment from `onEnter` redirects the move there; cancelling it as well would cancel the
    // move outright, and the D-pad would pass the segments by.
    val entersChosen = Modifier.focusProperties { onEnter = { chosenSegment.requestFocus() } }.focusGroup()
    Segments(options.size, chosen, size.tv, touch = false, fill = false, modifier.then(entersChosen)) { index ->
        val isChosen = index == chosen
        val progress = remember { TvFocusProgress() }
        TvFocusSurface(
            onClick = { onChoose(index) },
            look =
                FocusLook(
                    rest = Color.Transparent,
                    restLine = Color.Transparent,
                    focused = colors.accent,
                    tint = null,
                ),
            progress = progress,
            modifier =
                Modifier.fillMaxHeight()
                    .then(if (isChosen) Modifier.focusRequester(chosenSegment) else Modifier)
                    .semantics { selected = isChosen }
                    .testTag("segment:$index"),
        ) {
            Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                val ink =
                    remember(colors, isChosen, progress) {
                        progress.ink(colors.segmentInk(isChosen), colors.onAccentFocus)
                    }
                SegmentLabel(options[index], ink, size.label(VelvetTheme.type), size.tv.padding)
            }
        }
    }
}

/** The phone's segments, laid out as [fit] says: each one a tab that chooses itself, its word centred in it. */
@Composable
private fun PhoneSegments(
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    look: PhoneLook,
    fit: SegmentsFit,
    modifier: Modifier = Modifier,
) {
    Segments(options.size, chosen, fit.measure, touch = true, fill = look.fillWidth, modifier) { index ->
        Box(
            Modifier.pressable(
                    onClick = { onChoose(index) },
                    scale = PressScale.TAB,
                    role = Role.Tab,
                    contentDescription = look.descriptions?.getOrNull(index),
                )
                .semantics { selected = index == chosen }
                .testTag("segment:$index"),
            contentAlignment = Alignment.Center,
        ) {
            val colors = VelvetTheme.colors
            val ink = colors.segmentInk(index == chosen)
            SegmentLabel(options[index], remember(ink) { ColorProducer { ink } }, fit.label, fit.measure.padding)
        }
    }
}

/**
 * Segments that fill their width, however many, squeezed as they must be to fit it ([squeeze]): which is decided as it
 * is laid out, from the room it is given and the width its words need at the current font scale.
 */
@Composable
private fun SqueezedSegments(
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    look: PhoneLook,
    modifier: Modifier = Modifier,
) {
    val type = VelvetTheme.type
    val measurer = rememberTextMeasurer(cacheSize = MEASURED_WORDS)
    SubcomposeLayout(modifier) { constraints ->
        val fit =
            if (constraints.hasBoundedWidth) squeeze(options, look.size, type, measurer, constraints.maxWidth)
            else look.usualFit(type)
        val shown =
            subcompose(fit) { PhoneSegments(options, chosen, onChoose, look, fit) }
                .map { it.measure(constraints.copy(minWidth = 0)) }
        placeAll(shown, constraints)
    }
}

/**
 * Segments where they fit, else the picker: which is decided as it is laid out, from the room it is given and the width
 * its words need at the current font scale, measured without composing them.
 */
@Composable
private fun SegmentsOrPicker(
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    look: PhoneLook,
    picker: PickerSheet,
    modifier: Modifier = Modifier,
) {
    val size = look.size
    val type = VelvetTheme.type
    val measurer = rememberTextMeasurer(cacheSize = MOST_SEGMENTS)
    SubcomposeLayout(modifier) { constraints ->
        val usual = look.usualFit(type)
        val fits =
            options.size <= MOST_SEGMENTS &&
                segmentsWidth(words(options, usual.label, measurer), usual.measure) <= constraints.maxWidth
        val shown =
            subcompose(fits) {
                    if (fits) PhoneSegments(options, chosen, onChoose, look, usual)
                    else PickerPill(options, chosen, onChoose, picker, size = size)
                }
                .map { it.measure(constraints.copy(minWidth = 0)) }
        placeAll(shown, constraints)
    }
}

/** Lays out what was measured of a choice ([shown]) at its start. */
private fun SubcomposeMeasureScope.placeAll(shown: List<Placeable>, constraints: Constraints): MeasureResult {
    val width = shown.maxOfOrNull { it.width } ?: 0
    val height = shown.maxOfOrNull { it.height } ?: 0
    return layout(constraints.constrainWidth(width), constraints.constrainHeight(height)) {
        shown.forEach { it.place(0, 0) }
    }
}

/**
 * How the phone's segments of [options] at [size] fit [room] (in pixels, the capsule's inset included): the first of
 * these that does, with the most room beside each word that fits, from the usual down to 6 dp: the usual words, each
 * segment at least a finger's 48 across; the smaller words, as wide; the smaller words with no least width (every
 * segment still 48 tall). Where none does, the tightest of them.
 */
private fun Density.squeeze(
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
private fun Density.words(options: List<String>, style: TextStyle, measurer: TextMeasurer): List<Int> = options.map {
    measurer.measure(it, style, maxLines = 1, softWrap = false, density = this).size.width
}

/** How wide the phone's segments of [words] are laid out at [measure]: as [Segments] lays them, each word padded. */
private fun Density.segmentsWidth(words: List<Int>, measure: SegmentsMeasure): Int {
    val beside = measure.padding.roundToPx() * 2
    val least = measure.least.roundToPx()
    return words.sumOf { max(it + beside, least) } + measure.inset.roundToPx() * 2
}

/** A segment's word: the chosen one in the accent's `-text` ink, the others dim. */
private fun VelvetColorScheme.segmentInk(chosen: Boolean): Color = if (chosen) accentText else fgDim

@Composable
private fun SegmentLabel(text: String, ink: ColorProducer, style: TextStyle, padding: Dp) {
    BasicText(text, Modifier.padding(horizontal = padding), style = style, color = ink, maxLines = 1)
}

/**
 * The capsule and the travelling fill under [count] segments laid side by side, each as wide as its word, and where
 * they [fill] the width they are given, wider by an equal share of what the words leave: where each stands is noted as
 * they are laid out, and the fill is drawn between the two nearest the animated choice. The capsule is drawn
 * [measure]'s height in the middle of what is laid out. Where it is [touch]ed (the phone) it is laid out at least
 * [MinimumTouchTarget] tall and each segment spans that whole height (and is at least [measure]'s least across, the
 * phone's 48), so a finger has that much on every one; on TV the segments stand inside the capsule's inset.
 */
@Composable
private fun Segments(
    count: Int,
    chosen: Int,
    measure: SegmentsMeasure,
    touch: Boolean,
    fill: Boolean,
    modifier: Modifier = Modifier,
    segment: @Composable (Int) -> Unit,
) {
    val colors = VelvetTheme.colors
    val track = remember(count) { SegmentTrack(count, chosen) }
    LaunchedEffect(track, chosen) { track.at.animateTo(chosen.toFloat(), spring(TRAVEL_DAMPING, TRAVEL_STIFFNESS)) }
    Layout(
        content = { repeat(count) { segment(it) } },
        // The capsule's shapes are made once; as the fill travels, only drawing happens.
        modifier =
            modifier.drawWithCache {
                val drawn = measure.height.roundToPx().toFloat()
                val top = (size.height - drawn) / 2f
                val inset = measure.inset.roundToPx().toFloat()
                val half = HAIRLINE.toPx() / 2f
                val stroke = Stroke(HAIRLINE.toPx())
                val capsule = CornerRadius(drawn / 2f)
                val fillHeight = drawn - 2 * inset
                val fillCorner = CornerRadius(fillHeight / 2f)
                onDrawBehind {
                    drawRoundRect(colors.surface, Offset(0f, top), Size(size.width, drawn), capsule)
                    drawRoundRect(
                        colors.line,
                        Offset(half, top + half),
                        Size(size.width - 2 * half, drawn - 2 * half),
                        CornerRadius(capsule.x - half),
                        style = stroke,
                    )
                    val width = track.width()
                    if (width > 0f) {
                        drawRoundRect(
                            colors.accentSoft,
                            Offset(track.left(), top + inset),
                            Size(width, fillHeight),
                            fillCorner,
                        )
                    }
                }
            },
    ) { measurables, constraints ->
        val drawn = measure.height.roundToPx()
        val inset = measure.inset.roundToPx()
        val height = if (touch) max(drawn, MinimumTouchTarget.roundToPx()) else drawn
        val segmentHeight = if (touch) height else drawn - 2 * inset
        val least = measure.least.roundToPx()
        val shared =
            if (fill && constraints.hasBoundedWidth) {
                sharedWidths(measurables, segmentHeight, least, constraints.maxWidth - 2 * inset)
            } else {
                null
            }
        val placeables = measurables.mapIndexed { index, measurable ->
            val width = shared?.get(index)
            measurable.measure(
                Constraints(
                    minWidth = width ?: least,
                    maxWidth = width ?: Constraints.Infinity,
                    minHeight = segmentHeight,
                    maxHeight = segmentHeight,
                )
            )
        }
        val width = placeables.sumOf { it.width } + 2 * inset
        layout(width.coerceIn(constraints.minWidth, constraints.maxWidth), height) {
            val y = (height - segmentHeight) / 2
            var x = inset
            placeables.forEachIndexed { index, placeable ->
                track.note(index, x.toFloat(), placeable.width.toFloat())
                placeable.place(x, y)
                x += placeable.width
            }
        }
    }
}

/**
 * Each segment's width when they fill [room]: its word's own (at least [least]) and an equal share of what the words
 * leave, the odd pixels to the first ones. Null where the words take all of it, and each is as wide as its word.
 */
private fun sharedWidths(measurables: List<Measurable>, height: Int, least: Int, room: Int): IntArray? {
    val widths = IntArray(measurables.size) { max(measurables[it].maxIntrinsicWidth(height), least) }
    val left = room - widths.sum()
    if (widths.isEmpty() || left <= 0) return null
    val share = left / widths.size
    val odd = left % widths.size
    for (index in widths.indices) widths[index] += share + if (index < odd) 1 else 0
    return widths
}

/**
 * Where each segment stands (noted as they are laid out) and where the fill is on its way to: [at], a segment index.
 */
@Stable
private class SegmentTrack(count: Int, chosen: Int) {
    val at = Animatable(chosen.toFloat())
    private val lefts = FloatArray(count)
    private val widths = FloatArray(count)

    fun note(index: Int, left: Float, width: Float) {
        lefts[index] = left
        widths[index] = width
    }

    /** The fill's left edge now, read while drawing. */
    fun left(): Float = between(lefts)

    /** The fill's width now, read while drawing. */
    fun width(): Float = between(widths)

    private fun between(values: FloatArray): Float {
        val position = at.value.coerceIn(0f, (values.size - 1).toFloat())
        val from = floor(position).toInt()
        val to = ceil(position).toInt()
        return lerp(values[from], values[to], position - from)
    }
}
