package codes.afk.velvet.core.navigation.stage

import androidx.compose.runtime.mutableIntStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which change each pair of places is, the arithmetic every pose is made of, and the stacks' back rule. */
class StageMotionTest {
    private data object Home : NavKey

    private data object Search : NavKey

    private data object Library : NavKey

    private data class Page(val id: String) : NavKey

    private val homeRoot = Placed(Home, 0, Home)
    private val searchRoot = Placed(Search, 0, Search)
    private val pageOnSearch = Placed(Search, 1, Page("a"))
    private val pageOnPage = Placed(Search, 2, Page("b"))

    @Test
    fun `a page opened is a push, and another at the same depth arrives as one`() {
        assertEquals(PageChange.Push, changeFrom(searchRoot, pageOnSearch))
        assertEquals(PageChange.Push, changeFrom(pageOnSearch, pageOnPage))
        assertEquals(PageChange.Push, changeFrom(pageOnSearch, Placed(Search, 1, Page("c"))))
    }

    @Test
    fun `a page closed is a pop however many it goes back`() {
        assertEquals(PageChange.Pop, changeFrom(pageOnSearch, searchRoot))
        assertEquals(PageChange.Pop, changeFrom(pageOnPage, searchRoot))
    }

    @Test
    fun `a change of root is a tab change however deep either is`() {
        assertEquals(PageChange.Tab, changeFrom(homeRoot, searchRoot))
        assertEquals(PageChange.Tab, changeFrom(pageOnSearch, homeRoot))
        assertEquals(PageChange.Tab, changeFrom(Placed(Home, 1, Page("a")), pageOnSearch))
    }

    @Test
    fun `a tab further along comes in from the right`() {
        val roots = listOf<NavKey>(Home, Search, Library)
        assertEquals(1, tabDirection(Home, Search, roots))
        assertEquals(1, tabDirection(Search, Library, roots))
        assertEquals(-1, tabDirection(Library, Home, roots))
    }

    @Test
    fun `a key always goes back, and a swipe past 130 dp or faster than 45 dp a second goes too`() {
        assertTrue(backGoesOut(null, 0f, 130f, .45f))
        assertTrue("the platform starts a key's back as a gesture that goes nowhere", backGoesOut(0f, 0f, 130f, .45f))
        assertTrue(backGoesOut(131f, 0f, 130f, .45f))
        assertTrue(backGoesOut(20f, .5f, 130f, .45f))
        assertFalse(backGoesOut(129f, .44f, 130f, .45f))
    }

    @Test
    fun `a page comes in from the whole width and the page under goes left on the same value`() {
        val width = 1080f
        val under = -324f
        assertEquals(width, pageX(arrival = 0f, above = 0f, widthPx = width, underPx = under), 0f)
        assertEquals(width / 2f, pageX(arrival = .5f, above = 0f, widthPx = width, underPx = under), 0f)
        assertEquals(0f, pageX(arrival = 1f, above = 0f, widthPx = width, underPx = under), 0f)
        assertEquals(under, pageX(arrival = 1f, above = 1f, widthPx = width, underPx = under), 0f)
    }

    @Test
    fun `the dim under a page is Uta's and never passes it`() {
        assertEquals(0f, pushDim(0f, .26f), 0f)
        assertEquals(.13f, pushDim(.5f, .26f), 1e-5f)
        assertEquals(.26f, pushDim(1.01f, .26f), 0f)
    }

    @Test
    fun `a page off the screen casts no shadow on it`() {
        assertEquals(0f, pushShadowShare(0f, .12f), 0f)
        assertEquals(.5f, pushShadowShare(.06f, .12f), 1e-4f)
        assertEquals(1f, pushShadowShare(.5f, .12f), 0f)
    }

    @Test
    fun `back pops the tab, then goes to the first tab, then is the platform's`() {
        val stacks = stacks()
        stacks.selectTab(Search)
        stacks.push(Page("a"))
        assertEquals(listOf(Home, Search), stacks.visibleRoots())

        assertTrue(stacks.goBack())
        assertEquals(Search, stacks.top)
        assertTrue(stacks.goBack())
        assertEquals(Home, stacks.top)
        assertEquals(listOf(Home), stacks.visibleRoots())
        assertFalse(stacks.goBack())
    }

    @Test
    fun `a page is placed by its root and depth, so the same key on two tabs is two pages`() {
        val stacks = stacks()
        stacks.push(Page("a"))
        stacks.selectTab(Search)
        stacks.push(Page("a"))
        val onHome = stacks.placed(Home).last()
        val onSearch = stacks.placed(Search).last()
        assertEquals(Page("a"), onHome.key)
        assertTrue(onHome.contentKey != onSearch.contentKey)
    }

    private fun stacks() =
        TabStacks(
            listOf(Home, Search, Library),
            mapOf(
                Home to NavBackStack<NavKey>(Home),
                Search to NavBackStack<NavKey>(Search),
                Library to NavBackStack<NavKey>(Library),
            ),
            mutableIntStateOf(0),
        )
}
