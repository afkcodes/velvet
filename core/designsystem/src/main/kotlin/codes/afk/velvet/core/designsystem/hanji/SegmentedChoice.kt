package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.util.lerp
import codes.afk.velvet.core.designsystem.focus.FocusLook
import codes.afk.velvet.core.designsystem.focus.TvFocusProgress
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.ceil
import kotlin.math.floor
import kotlinx.collections.immutable.ImmutableList

/**
 * The chosen segment's fill travels on Hanji's snappy spring, settled (damping 28, stiffness 380: no overshoot here).
 */
private const val TRAVEL_DAMPING = 1f
private const val TRAVEL_STIFFNESS = 380f

/**
 * Hanji's segmented choice on the phone (`.hj-seg`): a few [options] in a capsule of the surface with a hairline, the
 * [chosen] one on the accent's soft tint with its word in the accent's `-text` ink, the others dim. One fill travels
 * between choices while drawing. A tap chooses ([onChoose]) and presses the segment as a tab does.
 */
@Composable
public fun SegmentedChoice(
    options: ImmutableList<String>,
    chosen: Int,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
    size: SegmentsSize = SegmentsSize.Regular,
) {
    Segments(options.size, chosen, size, modifier) { index ->
        Box(
            Modifier.fillMaxHeight()
                .pressable(onClick = { onChoose(index) }, scale = PressScale.TAB, role = Role.Tab)
                .semantics { selected = index == chosen }
                .testTag("segment:$index"),
            contentAlignment = Alignment.Center,
        ) {
            val colors = VelvetTheme.colors
            val ink = colors.segmentInk(index == chosen)
            SegmentLabel(options[index], remember(ink) { ColorProducer { ink } }, size)
        }
    }
}

/**
 * The same on TV: each segment takes D-pad focus (Left and Right move along, OK chooses with [onChoose]). Focus is the
 * one TV treatment for a control (ADR 0020, amended 2026-12-07): the segment grows a little and fills with the exact
 * accent, its word in the scheme's `onAccentFocus`; the chosen one keeps its tint while focus is elsewhere. Focus
 * coming into it lands on the chosen segment.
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
    Segments(options.size, chosen, size, modifier.then(entersChosen)) { index ->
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
                SegmentLabel(options[index], ink, size)
            }
        }
    }
}

/** A segment's word: the chosen one in the accent's `-text` ink, the others dim. */
private fun VelvetColorScheme.segmentInk(chosen: Boolean): Color = if (chosen) accentText else fgDim

@Composable
private fun SegmentLabel(text: String, ink: ColorProducer, size: SegmentsSize) {
    val type = VelvetTheme.type
    BasicText(
        text,
        Modifier.padding(horizontal = size.padding),
        style = if (size == SegmentsSize.Small) type.segmentSmall else type.segment,
        color = ink,
        maxLines = 1,
    )
}

/**
 * The capsule and the travelling fill under [count] segments laid side by side, each as wide as its word: where each
 * stands is noted as they are laid out, and the fill is drawn between the two nearest the animated choice.
 */
@Composable
private fun Segments(
    count: Int,
    chosen: Int,
    size: SegmentsSize,
    modifier: Modifier = Modifier,
    segment: @Composable (Int) -> Unit,
) {
    val colors = VelvetTheme.colors
    val track = remember(count) { SegmentTrack(count, chosen) }
    LaunchedEffect(track, chosen) { track.at.animateTo(chosen.toFloat(), spring(TRAVEL_DAMPING, TRAVEL_STIFFNESS)) }
    Layout(
        content = { repeat(count) { segment(it) } },
        modifier =
            // The capsule's shapes are made once; as the fill travels, only drawing happens.
            modifier.pillFill(colors.surface, colors.line).drawBehind {
                val inset = size.inset.toPx()
                val left = track.left()
                val width = track.width()
                if (width > 0f) {
                    val height = this.size.height - 2 * inset
                    drawRoundRect(
                        colors.accentSoft,
                        Offset(left, inset),
                        Size(width, height),
                        CornerRadius(height / 2f),
                    )
                }
            },
    ) { measurables, constraints ->
        val inset = size.inset.roundToPx()
        val inner = size.height.roundToPx() - 2 * inset
        val placeables = measurables.map { it.measure(Constraints.fixedHeight(inner)) }
        val width = placeables.sumOf { it.width } + 2 * inset
        layout(width.coerceIn(constraints.minWidth, constraints.maxWidth), size.height.roundToPx()) {
            var x = inset
            placeables.forEachIndexed { index, placeable ->
                track.note(index, x.toFloat(), placeable.width.toFloat())
                placeable.place(x, inset)
                x += placeable.width
            }
        }
    }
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
