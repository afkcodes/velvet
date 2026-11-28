package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SheetInk
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.frost.glassInlay
import codes.afk.velvet.core.designsystem.motion.Css
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.rememberEased
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlin.math.max
import kotlinx.collections.immutable.ImmutableList

/**
 * The mock's `.seasons` (`title.css`), concentric: a capsule 36 tall (a radius of 18) and 3 dp inside it on all four
 * sides, so the chosen one's pill is 30 tall with a radius of 15 and its curve follows the capsule's.
 */
internal object SegmentSizes {
    val Capsule = 36.dp
    val Inset = 3.dp

    /** `.seasons button`: 13 dp to each side of the words. */
    val Side = 13.dp

    /** `.seasons button span`: a count 5 dp after its label. */
    val CountGap = 5.dp

    /** The label's ink turns as a tab's does, over .25 s. */
    const val INK_MS = 250

    /** More choices than this are never segments: a segmented control is for a few short ones. */
    const val MOST = 4
}

/**
 * One choice of a [GlassSegments]: its [label] ("Season 2", "4K") and, when it helps, how many it holds ([count], after
 * the label and at the end of the picker's row) or a word about it for the picker's row alone ([detail]: "8 episodes").
 */
@Immutable
public class Segment(
    public val key: String,
    public val label: String,
    public val count: Int? = null,
    public val detail: String? = null,
)

/** What a [GlassSegments] stands on, which decides what its capsule is. */
@Stable
public sealed interface SegmentsSurface {
    /** Over the page (art, the room, a page's glow): a capsule of frost over [backdrop], as the tab bar is. */
    @Stable public data class OnPage(public val backdrop: Backdrop?) : SegmentsSurface

    /**
     * Inside a sheet or a panel that is already glass: a quiet fill on it, the chrome at 6 % under the frost's rim.
     * Never a blur of its own, which would read nothing the sheet has not blurred, or be the solid stand-in.
     */
    public data object OnGlass : SegmentsSurface
}

/**
 * Velvet's one choice of a few (a title's seasons, the sources' resolutions, All / Movies / Series, a catalog's
 * genres). It never scrolls: it is a segmented control where its segments fit, and a picker pill where they do not.
 *
 * **Segments**, for up to four short choices that fit on one line in the room it is given, at the current width and
 * font scale: a capsule on [surface], the [selected] one on a pill of the chrome (10 % on the page, 12 % on glass) in
 * semibold chrome, the others in the chrome at 52 %. A [Segment.count] follows its label, tertiary; on the chosen
 * segment it is secondary, which keeps it past 4.5:1 on glass's 12 % (tertiary there is 4.35:1). One highlight travels
 * to a new choice on `Feels.Snap`, x and width together, as the tab bar's does, drawn exactly where the chosen segment
 * is laid out, so at either end it is as far from the capsule's edge as from its top. A segment goes down as a tab does
 * when pressed; the capsule never moves.
 *
 * **A picker pill** otherwise ([PickerPill]): the same capsule showing the choice and a down glyph, which raises the
 * sheet with every choice as a row under [title].
 *
 * The switch is measured on every layout, so a larger font or a narrower room turns segments into the pill.
 */
@Composable
public fun GlassSegments(
    segments: ImmutableList<Segment>,
    selected: String,
    onSelect: (String) -> Unit,
    surface: SegmentsSurface,
    title: String,
    modifier: Modifier = Modifier,
) {
    val chosen = segments.indexOfFirst { it.key == selected }
    val words = @Composable { SegmentsWords(segments) }
    val capsule = @Composable { SegmentsCapsule(segments, chosen, onSelect, surface) }
    val pill = @Composable { PickerPill(segments, chosen, onSelect, surface, title) }
    SubcomposeLayout(modifier) { constraints ->
        val inset = SegmentSizes.Inset.roundToPx()
        val fits =
            segments.size <= SegmentSizes.MOST &&
                subcompose(Slot.Words, words).sumOf { it.maxIntrinsicWidth(Constraints.Infinity) } + inset * 2 <=
                    constraints.maxWidth
        val shown =
            subcompose(if (fits) Slot.Segments else Slot.Picker, if (fits) capsule else pill).map {
                it.measure(constraints.copy(minWidth = 0))
            }
        val width = shown.maxOfOrNull { it.width } ?: 0
        val height = shown.maxOfOrNull { it.height } ?: 0
        layout(width, height) { shown.forEach { it.place(0, 0) } }
    }
}

private enum class Slot {
    /** The segments' words alone, measured for the room they need and never placed. */
    Words,
    Segments,
    Picker,
}

/** The capsule of [surface]: frost over the page, a quiet fill on glass. */
internal fun Modifier.segmentsCapsule(surface: SegmentsSurface): Modifier =
    when (surface) {
        is SegmentsSurface.OnPage -> frostGlass(surface.backdrop)
        SegmentsSurface.OnGlass -> glassInlay(VelvetColors.chromeInlay)
    }

/** What the segments need side by side, as they are laid out: measured, never drawn, never read out. */
@Composable
private fun SegmentsWords(segments: ImmutableList<Segment>) {
    Row(Modifier.clearAndSetSemantics {}) {
        segments.forEach { SegmentWords(it, chosen = false, ink = { 0f }, readOut = false) }
    }
}

@Composable
private fun SegmentsCapsule(
    segments: ImmutableList<Segment>,
    chosen: Int,
    onSelect: (String) -> Unit,
    surface: SegmentsSurface,
) {
    val highlight = remember { SegmentsHighlight() }
    LaunchedEffect(highlight) { highlight.follow() }
    val lit = if (surface == SegmentsSurface.OnGlass) VelvetColors.chromeOnGlass else VelvetColors.chromeOn
    Layout(
        content = { segments.forEachIndexed { index, segment -> SegmentItem(segment, index == chosen, onSelect) } },
        modifier =
            Modifier.segmentsCapsule(surface)
                .drawBehind { with(highlight) { drawHighlight(lit) } }
                .selectableGroup()
                .testTag("segments:capsule"),
        measurePolicy = remember(highlight, chosen) { SegmentsPolicy(highlight, chosen) },
    )
}

@Composable
private fun SegmentItem(segment: Segment, chosen: Boolean, onSelect: (String) -> Unit) {
    val ink = rememberEased(if (chosen) 1f else 0f, SegmentSizes.INK_MS, Css.Ease)
    SegmentWords(
        segment,
        chosen,
        ink = { ink.value },
        modifier =
            Modifier.pressable({ onSelect(segment.key) }, scale = PressScale.TAB, role = Role.Tab)
                .semantics { selected = chosen }
                .testTag("segment:${segment.key}"),
    )
}

/**
 * A segment's words 13 dp in from its sides: the label, and its count 5 dp after it. Not [readOut] where they are only
 * measured for the room the segments need: nothing unplaced is ever read out or found.
 */
@Composable
private fun SegmentWords(
    segment: Segment,
    chosen: Boolean,
    ink: () -> Float,
    modifier: Modifier = Modifier,
    readOut: Boolean = true,
) {
    Row(
        modifier.padding(horizontal = SegmentSizes.Side),
        horizontalArrangement = Arrangement.spacedBy(SegmentSizes.CountGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(segment.label, chosen, ink, readOut)
        segment.count?.let {
            BasicText(
                it.toString(),
                if (readOut) Modifier else Modifier.clearAndSetSemantics {},
                style = VelvetTheme.typography.segment,
                color = { countInk(ink()) },
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/**
 * A segment's label, always as wide as it is in semibold: a choice changes its weight and nothing else, so no segment
 * and no end of the capsule moves when one is chosen, and the highlight goes to where the new one already stands.
 */
@Composable
private fun Label(label: String, chosen: Boolean, ink: () -> Float, readOut: Boolean) {
    val type = VelvetTheme.typography.segment
    val bold = remember(type) { type.copy(fontWeight = FontWeight.SemiBold) }
    // At rest the chrome at 52 %, or on the player's lighter frost over the film the sheet's quiet ink.
    val rest = SheetInk.segmentRest
    Layout(
        content = {
            // Measured for its width and never placed: it draws nothing and says nothing.
            BasicText(label, Modifier.clearAndSetSemantics {}, style = bold, maxLines = 1, softWrap = false)
            BasicText(
                label,
                if (readOut) Modifier else Modifier.clearAndSetSemantics {},
                style = if (chosen) bold else type,
                color = { lerp(rest, VelvetColors.chrome, ink().coerceIn(0f, 1f)) },
                maxLines = 1,
                softWrap = false,
            )
        }
    ) { (widest, shown), constraints ->
        val room = widest.measure(constraints)
        val words = shown.measure(constraints)
        val width = max(room.width, words.width)
        val height = max(room.height, words.height)
        layout(width, height) { words.place((width - words.width) / 2, (height - words.height) / 2) }
    }
}

/** A count's colour as its segment is chosen: tertiary to secondary. */
private fun countInk(chosen: Float): Color = lerp(VelvetColors.fg3, VelvetColors.fg2, chosen.coerceIn(0f, 1f))
