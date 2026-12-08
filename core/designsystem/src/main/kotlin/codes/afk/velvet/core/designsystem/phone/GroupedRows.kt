package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SwitchSize
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.hanji.RowGlyph
import codes.afk.velvet.core.designsystem.hanji.Status
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.hanji.ink
import codes.afk.velvet.core.designsystem.hanji.rememberStillRowInks
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** Over a group's card: the 24 dp between cards, then its label, 8 dp over the card. */
private val HeadTop = 24.dp
private val LabelBottom = 8.dp
private val Hairline = 1.dp

/**
 * A group's card (ADR 0020, amended 2026-12-08): the second surface at Hanji's medium radius, as Hanji's Card and
 * Appearance's paper cards; a row's words stand 16 dp in from its sides.
 */
private val CardRadius = VelvetRadius.md
private val CardSide = 16.dp

/** The divider between a card's rows: the paper's hairline at 60 % of its strength. */
private const val DIVIDER_STRENGTH = .6f

// Hanji's settings row (`.p50-set`, the mock's `.row`): 14 dp above and below, at least 56 tall for the thumb (65 with
// a second line), 16 dp between its parts; its glyph 20 dp in the dim ink.
private val RowHeight = 56.dp
private val RowVertical = 14.dp
private val RowGap = 16.dp
private val RowGlyph = 20.dp

/** A row with a control under its label: the control stands 10 dp under the label. */
private val UnderLabel = 10.dp

/** What stands at a row's end, put under its words where it is too wide beside them: 4 dp under them. */
private val UnderWords = 4.dp

// `.v`: 6 dp between a swatch and the value, the chevron 2 dp after it; a colour's swatch 14 dp with a hairline.
private val ValueGap = 6.dp
private val ChevronGap = 2.dp
private val ChevronSize = 16.dp
private val SwatchSize = 14.dp
private const val DETAIL_LINES = 3

/**
 * Where a row stands in its group's card on the phone. The card's top corners round over the [First] row and its foot's
 * under the [Last], all four round about a row [Alone], and a faint divider stands over every row but the first: never
 * between cards, never above the first row or below the last.
 */
public enum class GroupPlace(internal val first: Boolean, internal val last: Boolean) {
    Alone(first = true, last = true),
    First(first = true, last = false),
    Middle(first = false, last = false),
    Last(first = false, last = true);

    public companion object {
        /** The place of the row at [index] in a group of [count] rows. */
        public fun of(index: Int, count: Int): GroupPlace {
            require(index in 0 until count) { "Row $index of $count" }
            return when {
                count == 1 -> Alone
                index == 0 -> First
                index == count - 1 -> Last
                else -> Middle
            }
        }
    }
}

/**
 * What stands over a group's card on the phone: [top] of space (by default the 24 dp between cards), then its label
 * ([text], already uppercase) in the dim ink, where the card's words start and 8 dp over the card. With no [text] it is
 * the space alone. Each row draws its own part of the card ([GroupPlace]), so a group's rows can be the items of a lazy
 * list.
 */
@Composable
public fun GroupHead(text: String?, modifier: Modifier = Modifier, top: Dp = HeadTop) {
    val colors = VelvetTheme.colors
    Box(modifier.fillMaxWidth().padding(top = top)) {
        if (text != null) {
            BasicText(
                text,
                Modifier.padding(start = CardSide, end = CardSide, bottom = LabelBottom),
                style = VelvetTheme.type.groupLabel,
                color = { colors.fgDim },
                maxLines = 1,
            )
        }
    }
}

/**
 * One row of a group (Hanji's settings row): an optional [icon] in the dim ink, its [label] and an optional [detail]
 * under it, and at its end what [trailing] puts there (a [GroupValue], a [GroupSwitch], a status pill). [detailStyle]
 * sets the detail in another style (a masked link in DM Mono). A row with [onClick] never moves when pressed: it takes
 * a tint ([rowPress]); [press] is told of its presses (a switch's knob stretches with them).
 *
 * On the phone a row is its [place] in its group's card: the second surface, rounded where the card is, its words 16 dp
 * in, the divider over it from where its words start to the card's edge, and pressed, its whole part of the card takes
 * Hanji's pressed tint (the ink at 6 %), in the card's corners. A row with no [place] stands bare, its words at its
 * edges and nothing drawn around it: what it stands in is its caller's (the TV's setup rules a hairline under it).
 *
 * A row with a control of its own under the label ([below]: a segmented choice) stands at the top of its height, the
 * control 10 dp under the label.
 *
 * What stands at the end takes at most half the room beside the glyph and never leaves the words less than their
 * longest word: where it would (large type: "2 not answering" at twice the size) it goes under the words, 4 dp below
 * them, so no word is broken to make room for it.
 */
@Composable
public fun GroupRow(
    label: String,
    place: GroupPlace?,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
    detail: String? = null,
    detailStyle: TextStyle? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    press: PressSource? = null,
    below: (@Composable () -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val tap =
        if (onClick != null) Modifier.rowPress(onClick, onLongClick = onLongClick, source = press, place = place)
        else Modifier
    val parts = remember(icon != null, below != null) { RowParts(glyph = icon != null, atTop = below != null) }
    val card =
        if (place == null) Modifier
        else Modifier.cardPart(place, colors.surface2, colors.line, wordsStart = CardSide + glyphRoom(icon))
    Layout(
        content = {
            if (icon != null) VelvetIcon(icon, null, Modifier.size(RowGlyph), tint = colors.fgDim)
            Column {
                BasicText(label, style = type.rowTitle, color = { colors.fg })
                if (detail != null) {
                    BasicText(
                        detail,
                        style = detailStyle ?: type.sub,
                        color = { colors.fgDim },
                        maxLines = DETAIL_LINES,
                    )
                }
                if (below != null) {
                    Spacer(Modifier.height(UnderLabel))
                    below()
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(RowGap),
                verticalAlignment = Alignment.CenterVertically,
                content = trailing,
            )
        },
        modifier =
            modifier
                .fillMaxWidth()
                .then(card)
                .then(tap)
                .heightIn(min = RowHeight)
                .padding(horizontal = if (place == null) 0.dp else CardSide, vertical = RowVertical),
        measurePolicy = parts,
    )
}

/** How far a row's words stand past its glyph's start: the glyph and the gap after it, or nothing. */
private fun glyphRoom(icon: VelvetGlyph?): Dp = if (icon == null) 0.dp else RowGlyph + RowGap

/**
 * A row's part of its card: the card's [surface] at [place]'s corners, and over every row but the first the divider,
 * the paper's [line] at a little more than half its strength, from [wordsStart] to the card's edge. Drawn with nothing
 * allocated.
 */
private fun Modifier.cardPart(place: GroupPlace, surface: Color, line: Color, wordsStart: Dp): Modifier {
    val divider = line.copy(alpha = line.alpha * DIVIDER_STRENGTH)
    return drawBehind {
        drawCardPart(surface, place)
        if (!place.first) {
            val start = wordsStart.toPx()
            drawRect(divider, Offset(start, 0f), Size(size.width - start, Hairline.toPx()))
        }
    }
}

/**
 * [color] over this row's part of its card, at [alpha]: [place]'s corners round at [CardRadius], the rest square, so
 * the rows of a card meet edge to edge. Nothing is allocated: a row with one round end is a rounded rectangle a radius
 * longer, its other end cut off at the row's edge.
 */
internal fun DrawScope.drawCardPart(color: Color, place: GroupPlace, alpha: Float = 1f) {
    val radius = CardRadius.toPx()
    when (place) {
        GroupPlace.Alone -> drawRoundRect(color, cornerRadius = CornerRadius(radius), alpha = alpha)
        GroupPlace.Middle -> drawRect(color, alpha = alpha)
        GroupPlace.First,
        GroupPlace.Last ->
            clipRect {
                drawRoundRect(
                    color,
                    topLeft = Offset(0f, if (place.first) 0f else -radius),
                    size = Size(size.width, size.height + radius),
                    cornerRadius = CornerRadius(radius),
                    alpha = alpha,
                )
            }
    }
}

/**
 * How a [GroupRow] lays out its parts: the glyph (where [glyph]), the words, and what stands at the end, 16 dp apart in
 * a line, each centred on the row's height (at its top where [atTop]: a control under the label), as a row of them
 * would; the words take what the others leave. Where the end would take more than half the room beside the glyph, or
 * leave the words less than their longest word, it stands under the words instead, and the words take all of that room.
 */
private class RowParts(private val glyph: Boolean, private val atTop: Boolean) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gap = RowGap.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val icon = if (glyph) measurables.first().measure(loose) else null
        val width = constraints.maxWidth
        val room = width - (icon?.let { it.width + gap } ?: 0)
        val wordsPart = measurables[measurables.size - 2]
        val endPart = measurables.last()
        val stacked = endGoesUnder(wordsPart, endPart, room, gap, constraints.maxHeight)
        val end = endPart.measure(loose.copy(maxWidth = room))
        val wordsWidth = if (stacked || end.width == 0) room else (room - end.width - gap).coerceAtLeast(0)
        val words = wordsPart.measure(loose.copy(minWidth = wordsWidth, maxWidth = wordsWidth))
        val parts = Parts(icon, words, end, start = width - room)
        return if (stacked) stacked(parts, width, constraints.minHeight)
        else inLine(parts, width, constraints.minHeight)
    }

    /**
     * Whether what stands at the end ([endPart]) goes under the words ([wordsPart]): it would take more than half the
     * [room], or leave the words less than their longest word. Only a row with something at its end asks its words how
     * narrow they go: a control under the label may not answer that, and has nothing to make room for.
     */
    private fun endGoesUnder(wordsPart: Measurable, endPart: Measurable, room: Int, gap: Int, height: Int): Boolean {
        val endWidth = endPart.maxIntrinsicWidth(height)
        if (endWidth == 0) return false
        return endWidth * 2 > room || wordsPart.minIntrinsicWidth(height) > room - endWidth - gap
    }

    /** The parts in a line, each centred on the row's height (at its top with a control under the label). */
    private fun MeasureScope.inLine(parts: Parts, width: Int, minHeight: Int): MeasureResult {
        val icon = parts.icon
        val height = maxOf(minHeight, icon?.height ?: 0, parts.words.height, parts.end.height)
        val vertical = if (atTop) Alignment.Top else Alignment.CenterVertically
        return layout(width, height) {
            icon?.place(0, vertical.align(icon.height, height))
            parts.words.place(parts.start, vertical.align(parts.words.height, height))
            parts.end.place(width - parts.end.width, vertical.align(parts.end.height, height))
        }
    }

    /** The end under the words, where they start; the glyph beside the words. */
    private fun MeasureScope.stacked(parts: Parts, width: Int, minHeight: Int): MeasureResult {
        val icon = parts.icon
        val under = parts.words.height + UnderWords.roundToPx()
        val height = maxOf(minHeight, icon?.height ?: 0, under + parts.end.height)
        return layout(width, height) {
            icon?.place(0, Alignment.CenterVertically.align(icon.height, parts.words.height))
            parts.words.place(parts.start, 0)
            parts.end.place(parts.start, under)
        }
    }

    /** A row's measured parts; the words (and, stacked, the end) stand at [start]. */
    private class Parts(val icon: Placeable?, val words: Placeable, val end: Placeable, val start: Int)
}

/**
 * The end of a row that opens something or says something (the mock's `.v`): an optional colour's [swatch], the [value]
 * in the dim ink, and the chevron when the row leads somewhere. A [tone] sets the value in that status's readable ink
 * instead (what needs attention, in amber). In a focusable TV row, pass its [inks]: the value and the chevron then turn
 * with its focus.
 */
@Composable
public fun GroupValue(
    value: String?,
    modifier: Modifier = Modifier,
    swatch: Color? = null,
    chevron: Boolean = true,
    inks: TvRowInks = rememberStillRowInks(),
    tone: Status? = null,
) {
    val colors = VelvetTheme.colors
    val toned = tone?.ink(colors)
    val words = remember(toned, inks) { if (toned != null) ColorProducer { toned } else inks.dim }
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ChevronGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(ValueGap), verticalAlignment = Alignment.CenterVertically) {
            if (swatch != null) Swatch(swatch)
            if (!value.isNullOrEmpty()) {
                BasicText(value, style = VelvetTheme.type.meta, color = words, maxLines = 1)
            }
        }
        // The dim ink, not the quiet one: a glyph needs 3:1 on every surface a row stands on.
        if (chevron) RowGlyph(VelvetGlyph.ChevronRight, colors.fgDim, inks, Modifier.size(ChevronSize))
    }
}

/** A colour as a small round sample, held apart from what it stands on by a hairline. */
@Composable
public fun Swatch(color: Color, modifier: Modifier = Modifier) {
    val line = VelvetTheme.colors.line
    Spacer(
        modifier.size(SwatchSize).drawBehind {
            val stroke = Hairline.toPx()
            drawCircle(color)
            drawCircle(line, radius = size.minDimension / 2f - stroke / 2f, style = Stroke(stroke))
        }
    )
}

/** The switch at the end of a row, pressed with its row ([press]). */
@Composable
public fun GroupSwitch(on: Boolean, modifier: Modifier = Modifier, press: PressSource? = null) {
    VelvetSwitch(on, modifier, press, SwitchSize.Large)
}

/** A hairline across this, at its top or its foot, drawn with nothing allocated. */
public fun Modifier.hairlineAt(color: Color, top: Boolean): Modifier = drawBehind {
    val height = Hairline.toPx()
    drawRect(color, Offset(0f, if (top) 0f else size.height - height), Size(size.width, height))
}
