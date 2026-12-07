package codes.afk.velvet.feature.detail

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.DpRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/**
 * Checks that every word of the text [matcher] finds is laid out and in its bounds: no line ellipsized, the last ending
 * with the text, no line wider than the text's layout and none past its foot. (A plain text's result is made at its
 * constraints' width, so its `didOverflowWidth` is no measure of it.) Gives the layout, for more checks.
 */
internal fun SemanticsNodeInteractionsProvider.assertLaidOutWhole(matcher: SemanticsMatcher): TextLayoutResult {
    val node = onNode(matcher, useUnmergedTree = true).fetchSemanticsNode()
    val layouts = mutableListOf<TextLayoutResult>()
    node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
    val layout = layouts.single()
    val text = layout.layoutInput.text
    val lines = layout.lineCount
    repeat(lines) { line ->
        assertFalse("\"$text\" is ellipsized on line $line", layout.isLineEllipsized(line))
        assertTrue("\"$text\" is cut on line $line", layout.getLineRight(line) <= layout.size.width + 1f)
    }
    assertEquals("all of \"$text\" is laid out", text.length, layout.getLineEnd(lines - 1))
    assertFalse("\"$text\" runs past its foot", layout.didOverflowHeight)
    return layout
}

/** Where what [matcher] finds is, in the unmerged tree. */
internal fun SemanticsNodeInteractionsProvider.boundsOf(matcher: SemanticsMatcher): DpRect =
    onNode(matcher, useUnmergedTree = true).getBoundsInRoot()

/** Whether [this] and [other] share any area. */
internal infix fun DpRect.overlaps(other: DpRect): Boolean =
    left < other.right && other.left < right && top < other.bottom && other.top < bottom
