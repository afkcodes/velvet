package codes.afk.velvet.core.designsystem.theme

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/**
 * A block exactly as tall as the mock's CSS box, rounded to a pixel once. A text line rounds up to whole pixels (a 26
 * dp line is 71.5 px at 440 dpi, laid out as 72) and so does every gap beside it (14 dp is 38.5 px, 39), so a stack of
 * sections drifts from the mock by a pixel a section: 1.6 dp about 400 dp down. Give the block [height], the sum of its
 * parts in dp as the mock has them (a section's space, heading, gap and cards), and it is that tall to the nearest
 * pixel; the content is laid out at its own height and placed at the top, so a last line a pixel taller is never cut.
 *
 * The mock is drawn at the default font size. When the user enlarges the font ([Density.fontScale] above 1) the height
 * is a minimum: the block is as tall as its content needs, never shorter than the mock, so a caption or a heading grows
 * with its text instead of running into what is below. At the default size nothing changes.
 *
 * This is the one place pages compensate: Home's sections, Search, Library, Settings, See all, the add-on page and the
 * title page all use it.
 */
public fun Modifier.mockHeight(height: Dp): Modifier = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
    val mock = height.roundToPx()
    layout(content.width, if (fontScale > 1f) maxOf(mock, content.height) else mock) { content.place(0, 0) }
}
