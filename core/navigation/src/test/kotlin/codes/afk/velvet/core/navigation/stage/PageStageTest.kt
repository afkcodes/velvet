package codes.afk.velvet.core.navigation.stage

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.lifecycle.Lifecycle
import androidx.navigationevent.NavigationEvent
import codes.afk.velvet.core.testing.PhoneScreenshotTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Uta's stage on the phone: a page pushed comes in from the right over the page under it, which goes left; a pop is the
 * same backwards; a tab fades in; the back gesture takes the page with the finger and goes or returns by Uta's
 * thresholds; the chrome goes under with its root. The clock is by hand, so a transition is seen in flight, and the
 * stills are frames of it.
 */
class PageStageTest : PhoneScreenshotTest() {
    private val harness = StageHarness()

    private fun start(reduced: Boolean = false) {
        compose.setContent { harness.Content(reduced = reduced) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun page(name: String): SemanticsNodeInteraction = compose.onNodeWithTag("page:$name")

    private fun left(name: String): Float = page(name).getBoundsInRoot().left.value

    private fun width(): Float = compose.onRoot().getBoundsInRoot().right.value

    private fun change(block: TabStacks.() -> Unit) {
        compose.runOnIdle { harness.stacks.block() }
        compose.waitForIdle()
        compose.mainClock.advanceTimeByFrame()
    }

    private fun settle() = compose.mainClock.advanceTimeBy(SETTLED_MS)

    /** The finger lifts and the system says back. */
    private fun letGo() {
        compose.runOnIdle { harness.back.backCompleted() }
        compose.waitForIdle()
    }

    @Test
    fun `a page pushed comes in from the right while the page under goes left`() {
        start()
        change { push(Page("Album")) }
        compose.mainClock.advanceTimeBy(MID_MS)
        val coming = left("Album")
        val under = left("HomeTab")
        assertTrue("the page is on its way in: $coming", coming > 0f && coming < width())
        assertTrue("the page under goes left, no further than 118 dp: $under", under < 0f && under >= -UNDER_DP)
        capture("phone-stage-push-mid")

        settle()
        assertEquals(0f, left("Album"), .5f)
        page("HomeTab").assertIsNotDisplayed()
    }

    @Test
    fun `a pop is the push backwards, and the page under comes back from the left`() {
        start()
        change { push(Page("Album")) }
        settle()
        change { goBack() }
        compose.mainClock.advanceTimeBy(MID_MS)
        assertTrue(left("Album") > 0f)
        assertTrue(left("HomeTab") < 0f)
        settle()
        assertEquals(0f, left("HomeTab"), .5f)
        page("Album").assertIsNotDisplayed()
    }

    @Test
    fun `another tab fades in over the last, then the last is put away`() {
        start()
        change { selectTab(SearchTab) }
        compose.mainClock.advanceTimeBy(TAB_MID_MS)
        page("HomeTab").assertIsDisplayed()
        page("SearchTab").assertIsDisplayed()
        val slide = left("SearchTab")
        assertTrue("it comes 16 dp from its side: $slide", slide > 0f && slide <= TAB_DP)
        capture("phone-stage-tab-mid")

        settle()
        page("HomeTab").assertIsNotDisplayed()
        assertEquals(0f, left("SearchTab"), .5f)
    }

    @Test
    fun `a tab left and come back to is as it was`() {
        start()
        change { push(Page("Album")) }
        settle()
        change { selectTab(LibraryTab) }
        settle()
        change { selectTab(HomeTab) }
        settle()
        page("Album").assertIsDisplayed()
        assertEquals(0f, left("Album"), .5f)
    }

    @Test
    fun `the back swipe takes the page with the finger and lets it go past 130 dp`() {
        start()
        change { push(Page("Album")) }
        settle()
        swipe(to = 200f, frames = SWIPE_FRAMES)
        val held = left("Album")
        assertTrue("the page is under the finger: $held", held > 100f)
        capture("phone-stage-back-mid")

        letGo()
        compose.mainClock.advanceTimeBy(BACK_OUT_MID_MS)
        assertTrue("it goes on out from where the finger left it", left("Album") > held)
        settle()
        assertEquals(listOf(HomeTab), harness.stacks.stackOf(HomeTab).toList())
        assertEquals(0f, left("HomeTab"), .5f)
        page("Album").assertDoesNotExist()
    }

    @Test
    fun `a short slow back swipe returns the page`() {
        start()
        change { push(Page("Album")) }
        settle()
        swipe(to = 60f, frames = SLOW_FRAMES)
        letGo()
        settle()
        assertEquals(Page("Album"), harness.stacks.top)
        assertEquals(0f, left("Album"), .5f)
    }

    @Test
    fun `the chrome goes under with its root and comes back with it`() {
        start()
        compose.onNodeWithTag("chrome").assertIsDisplayed()
        change { push(Page("Album")) }
        compose.mainClock.advanceTimeBy(MID_MS)
        assertTrue(compose.onNodeWithTag("chrome").getBoundsInRoot().left.value < width() / 4f + .5f)
        settle()
        compose.onNodeWithTag("chrome").assertIsNotDisplayed()
        change { goBack() }
        settle()
        compose.onNodeWithTag("chrome").assertIsDisplayed()
    }

    @Test
    fun `a page that keeps the tab bar comes in under it, which holds still, and then carries it as a root does`() {
        start()
        val rest = compose.onNodeWithTag("chrome").getBoundsInRoot().left.value
        change { push(KEEPS) }
        compose.mainClock.advanceTimeBy(MID_MS)
        assertTrue("the page is on its way in", left("Title") > 1f)
        assertEquals("the bar holds still", rest, compose.onNodeWithTag("chrome").getBoundsInRoot().left.value, .5f)
        settle()
        compose.onNodeWithTag("chrome").assertIsDisplayed()

        change { push(Page("Album")) }
        compose.mainClock.advanceTimeBy(MID_MS)
        assertTrue(compose.onNodeWithTag("chrome").getBoundsInRoot().left.value < rest)
        settle()
        compose.onNodeWithTag("chrome").assertIsNotDisplayed()

        change { goBack() }
        settle()
        compose.onNodeWithTag("chrome").assertIsDisplayed()
        change { goBack() }
        compose.mainClock.advanceTimeBy(MID_MS)
        assertEquals(
            "and holds still as it leaves",
            rest,
            compose.onNodeWithTag("chrome").getBoundsInRoot().left.value,
            .5f,
        )
    }

    @Test
    fun `the page that turns the screen cross-fades in and out, and the page under stays where it is`() {
        start()
        change { push(TURNS) }
        compose.mainClock.advanceTimeBy(TAB_MID_MS)
        page("Player").assertIsDisplayed()
        page("HomeTab").assertIsDisplayed()
        assertEquals("it does not slide", 0f, left("Player"), .5f)
        assertEquals("the page under does not go left", 0f, left("HomeTab"), .5f)
        settle()
        page("HomeTab").assertIsNotDisplayed()

        change { goBack() }
        compose.mainClock.advanceTimeBy(TAB_MID_MS)
        page("HomeTab").assertIsDisplayed()
        assertEquals(0f, left("Player"), .5f)
        settle()
        page("Player").assertDoesNotExist()
    }

    @Test
    fun `a page under the player stops at created, so what it collects can't ask for frames, and resumes on return`() {
        start()
        change { push(TURNS) }
        settle()
        assertEquals(Lifecycle.State.RESUMED, harness.lifecycleOf("Player"))
        assertEquals(Lifecycle.State.CREATED, harness.lifecycleOf("HomeTab"))

        change { goBack() }
        settle()
        assertEquals(Lifecycle.State.RESUMED, harness.lifecycleOf("HomeTab"))
    }

    @Test
    fun `a page stays resumed while the page coming in over it still shows it`() {
        start()
        change { push(Page("Album")) }
        compose.mainClock.advanceTimeBy(MID_MS)
        assertEquals(Lifecycle.State.RESUMED, harness.lifecycleOf("HomeTab"))
        settle()
        assertEquals(Lifecycle.State.CREATED, harness.lifecycleOf("HomeTab"))
        assertEquals(Lifecycle.State.RESUMED, harness.lifecycleOf("Album"))
    }

    @Test
    fun `the pages of a tab left stop at created and resume when it is chosen again`() {
        start()
        change { push(Page("Album")) }
        settle()
        change { selectTab(LibraryTab) }
        settle()
        assertEquals(Lifecycle.State.CREATED, harness.lifecycleOf("Album"))
        assertEquals(Lifecycle.State.RESUMED, harness.lifecycleOf("LibraryTab"))

        change { selectTab(HomeTab) }
        settle()
        assertEquals(Lifecycle.State.RESUMED, harness.lifecycleOf("Album"))
        assertEquals(Lifecycle.State.CREATED, harness.lifecycleOf("HomeTab"))
    }

    @Test
    fun `under reduced motion a page simply lands`() {
        start(reduced = true)
        change { push(Page("Album")) }
        compose.mainClock.advanceTimeByFrame()
        assertEquals(0f, left("Album"), .5f)
    }

    /** A back gesture from the left edge, the finger moving to [to] dp over [frames] frames. */
    private fun swipe(to: Float, frames: Int) {
        val density = compose.density.density
        compose.runOnIdle { harness.back.backStarted(event(0f, 0L)) }
        for (i in 1..frames) {
            val x = to * i / frames * density
            compose.runOnIdle { harness.back.backProgressed(event(x, i * FRAME_MS)) }
            compose.mainClock.advanceTimeByFrame()
        }
    }

    private fun event(x: Float, at: Long) =
        NavigationEvent(
            touchX = x,
            touchY = 0f,
            progress = 0f,
            swipeEdge = NavigationEvent.EDGE_LEFT,
            frameTimeMillis = at,
        )

    private companion object {
        const val MID_MS = 120L
        const val BACK_OUT_MID_MS = 48L
        const val TAB_MID_MS = 80L
        const val SETTLED_MS = 1_500L
        const val UNDER_DP = 118f
        const val TAB_DP = 16f
        const val SWIPE_FRAMES = 12
        const val SLOW_FRAMES = 60
        const val FRAME_MS = 16L
    }
}
