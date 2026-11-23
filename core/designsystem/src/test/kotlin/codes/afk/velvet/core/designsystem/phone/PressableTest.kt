package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.width
import codes.afk.velvet.core.designsystem.motion.PressScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A press in a list, as Uta's tiles press: down as the finger lands, to the tile's depth with no wobble, back on the
 * release spring, and nothing at all for a finger that turns out to be a scroll. The clock is by hand, so a press is
 * sampled in flight. A card's width is that of what stands inside the layer that scales it.
 */
@RunWith(RobolectricTestRunner::class)
class PressableTest {
    @get:Rule val rule = createComposeRule()

    private val clicks = mutableIntStateOf(0)
    private val inner = mutableIntStateOf(0)

    private fun cards() {
        rule.setContent {
            LazyColumn {
                items(CARDS) { index ->
                    Box(
                        Modifier.fillMaxWidth()
                            .height(CARD_HEIGHT.dp)
                            .testTag("card$index")
                            .pressable(onClick = { clicks.intValue++ }, scale = PressScale.TILE)
                    ) {
                        Box(Modifier.matchParentSize().testTag("face$index"))
                        Box(Modifier.size(BUTTON.dp).testTag("button$index").pressable(onClick = { inner.intValue++ }))
                    }
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.waitForIdle()
    }

    private fun width() = rule.onNodeWithTag("face0", useUnmergedTree = true).getBoundsInRoot().width.value

    private fun down() = rule.onNodeWithTag("card0").performTouchInput { down(center) }

    @Test
    fun `it starts going down as the finger lands, before the click handling says so`() {
        cards()
        val rest = width()
        down()
        rule.mainClock.advanceTimeBy(BEFORE_THE_TAP_TIMEOUT)
        assertTrue("at ${width()} of $rest", width() < rest)
    }

    @Test
    fun `it reaches the card's depth in its time and stops there, with no wobble past it`() {
        cards()
        val rest = width()
        down()
        var least = rest
        repeat(FRAMES_HELD) {
            rule.mainClock.advanceTimeBy(FRAME)
            val now = width()
            assertTrue("it never comes back up on the way down: $now after $least", now <= least + TOLERANCE)
            least = minOf(least, now)
        }
        assertEquals(rest * PressScale.TILE, least, TOLERANCE)
    }

    @Test
    fun `a quick tap shows, clicks once and comes back`() {
        cards()
        val rest = width()
        down()
        rule.mainClock.advanceTimeBy(BEFORE_THE_TAP_TIMEOUT)
        assertTrue(width() < rest)
        rule.onNodeWithTag("card0").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(SETTLED)
        assertEquals(1, clicks.intValue)
        assertEquals(rest, width(), TOLERANCE)
    }

    @Test
    fun `a finger that turns out to be a scroll lets go, and nothing is clicked`() {
        cards()
        val rest = width()
        down()
        rule.mainClock.advanceTimeBy(BEFORE_THE_TAP_TIMEOUT)
        repeat(2) {
            rule.onNodeWithTag("card0").performTouchInput { moveBy(Offset(0f, -viewConfiguration.touchSlop * 3)) }
            rule.mainClock.advanceTimeBy(FRAME)
        }
        rule.mainClock.advanceTimeBy(SETTLED)
        assertEquals("back with the finger still down", rest, width(), TOLERANCE)
        rule.onNodeWithTag("card0").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(SETTLED)
        assertEquals(0, clicks.intValue)
    }

    @Test
    fun `a press on a button inside a card is the button's, and the card stays still`() {
        cards()
        val rest = width()
        rule.onNodeWithTag("button0").performTouchInput { down(center) }
        rule.mainClock.advanceTimeBy(BEFORE_THE_TAP_TIMEOUT)
        assertEquals(rest, width(), 0f)
        rule.onNodeWithTag("button0").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(SETTLED)
        assertEquals(1, inner.intValue)
        assertEquals(0, clicks.intValue)
    }

    private companion object {
        const val CARDS = 3
        const val CARD_HEIGHT = 200
        const val BUTTON = 48
        const val FRAME = 16L
        const val BEFORE_THE_TAP_TIMEOUT = 48L
        const val FRAMES_HELD = 30
        const val SETTLED = 1_000L
        const val TOLERANCE = .5f
    }
}
