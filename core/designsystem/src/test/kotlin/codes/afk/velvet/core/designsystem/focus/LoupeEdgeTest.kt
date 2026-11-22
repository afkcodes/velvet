package codes.afk.velvet.core.designsystem.focus

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import codes.afk.velvet.core.designsystem.support.RowHarness
import codes.afk.velvet.core.designsystem.support.centerPx
import codes.afk.velvet.core.designsystem.support.pixels
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The edge padding is the overscan margin: a television may crop what is outside it, and the headings sit on it. Loupe
 * opens room around the focused card, and where that room would push a card left of the padding (a row that cannot
 * scroll, or focus near its start) it opens to the right instead.
 */
@OptIn(ExperimentalTestApi::class)
class LoupeEdgeTest : RowHarness(LoupeFocusStyle) {
    /** The leftmost pixel any card of the row draws on its middle line. */
    private fun leftmostPx(index: Int): Int {
        val (_, y) = node("card:$index").centerPx()
        return pixels().runs(y).first().first
    }

    private fun assertInsideTheEdge(what: String) {
        val left = leftmostPx(0)
        assertTrue("$what: the first card starts at $left px, the edge is $EDGE_PX", left >= EDGE_PX - SLACK_PX)
    }

    private fun showShort() = show(count = SHORT_ROW)

    @Test
    fun aRowThatCannotScrollKeepsItsFirstCardInsideTheEdgeAtRest() {
        showShort()
        assertInsideTheEdge("at rest")
    }

    @Test
    fun aRowThatCannotScrollKeepsItsFirstCardInsideTheEdgeWhateverIsFocused() {
        showShort()
        for (index in listOf(0, 1, 3)) {
            focus(index)
            assertInsideTheEdge("focused on card $index")
        }
    }

    @Test
    fun aRowThatCannotScrollKeepsItsFirstCardInsideTheEdgeWhileFocusMoves() {
        showShort()
        focus(0)
        repeat(3) {
            pressAndSettle(Key.DirectionRight)
            assertInsideTheEdge("after a press to the right")
        }
        repeat(3) {
            pressAndSettle(Key.DirectionLeft)
            assertInsideTheEdge("after a press to the left")
        }
    }

    @Test
    fun aLongRowKeepsItsFirstCardInsideTheEdgeAtRestAndOnCardZero() {
        show()
        assertInsideTheEdge("at rest")
        focus(0)
        assertInsideTheEdge("focused on card 0")
    }

    @Test
    fun aLongRowPinsTheFocusedCardOnTheEdgeAndNeverLeftOfIt() {
        show()
        for (index in listOf(1, 3)) {
            focus(index)
            val left = node("card:$index").fetchSemanticsNode().positionInRoot.x
            assertTrue("card $index starts at $left px, the edge is $EDGE_PX", left >= EDGE_PX - SLACK_PX)
        }
    }

    private companion object {
        const val SHORT_ROW = 6
        const val SLACK_PX = 1
    }
}
