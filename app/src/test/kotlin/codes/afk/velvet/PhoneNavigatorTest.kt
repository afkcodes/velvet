package codes.afk.velvet

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.navigation.Streams
import codes.afk.velvet.core.navigation.stage.TabStacks
import codes.afk.velvet.core.ui.TopDestination
import org.junit.Assert.assertEquals
import org.junit.Test

/** The phone keeps a stack per tab, as Uta does: a tab left and come back to is as it was. */
class PhoneNavigatorTest {
    private val home = NavBackStack<NavKey>(Home)
    private val search = NavBackStack<NavKey>(Search)
    private val library = NavBackStack<NavKey>(Library)
    private val setup = NavBackStack<NavKey>(Setup)
    private val selected = mutableIntStateOf(0)
    private val streams = Streams("movie", "tt1", "Dune")
    private val player = Player("movie", "tt1", "Dune")

    private fun navigator(firstRun: Boolean = false) =
        PhoneNavigator(
            tabs = TabStacks(PhoneTabRoots, mapOf(Home to home, Search to search, Library to library), selected),
            firstRun = TabStacks(listOf(Setup), mapOf(Setup to setup), mutableIntStateOf(0)),
            tabbed = mutableStateOf(!firstRun),
        )

    @Test
    fun `a title's page opens on the tab it was asked from, with its player over it`() {
        val navigator = navigator()
        navigator.select(TopDestination.Search)
        navigator.openDetail(ContentType.Series, "tt5")
        navigator.openPlayer("series", "tt5:2:3", "Severance")

        assertEquals(listOf(Search, Detail("series", "tt5"), Player("series", "tt5:2:3", "Severance")), search.toList())
        assertEquals(listOf(Home), home.toList())
    }

    @Test
    fun `a page opens on the tab it was asked from, and the other tabs keep theirs`() {
        val navigator = navigator()
        navigator.select(TopDestination.Search)
        navigator.push(streams)
        navigator.select(TopDestination.Home)
        navigator.push(Settings)

        assertEquals(listOf(Home, Settings), home.toList())
        assertEquals(listOf(Search, streams), search.toList())
        navigator.select(TopDestination.Search)
        assertEquals(streams, navigator.stacks.top)
    }

    @Test
    fun `choosing the tab you are on takes it back to its root`() {
        val navigator = navigator()
        navigator.select(TopDestination.Library)
        navigator.push(streams)
        navigator.openPlayer(streams)
        navigator.select(TopDestination.Library)

        assertEquals(listOf(Library), library.toList())
        assertEquals(Library, navigator.stacks.top)
    }

    @Test
    fun `back pops the tab, then goes to Home, then has nothing to do`() {
        val navigator = navigator()
        navigator.select(TopDestination.Search)
        navigator.push(streams)

        navigator.back()
        assertEquals(Search, navigator.stacks.top)
        navigator.back()
        assertEquals(Home, navigator.stacks.top)
        navigator.back()
        assertEquals(Home, navigator.stacks.top)
        assertEquals("Search keeps its stack", listOf(Search), search.toList())
    }

    @Test
    fun `another release from the player puts the list in its place`() {
        val navigator = navigator()
        navigator.push(streams)
        navigator.openPlayer(streams)
        navigator.openPlayer(streams)
        assertEquals(listOf(Home, streams, player), home.toList())

        navigator.chooseAnother(player)
        assertEquals(listOf(Home, streams), home.toList())
    }

    @Test
    fun `the first run is Setup alone, and adding an add-on opens the tabs at Home`() {
        val navigator = navigator(firstRun = true)
        assertEquals(Setup, navigator.stacks.top)
        assertEquals(listOf(Setup), navigator.stacks.roots)

        navigator.openHome()
        assertEquals(Home, navigator.stacks.top)
        assertEquals(PhoneTabRoots, navigator.stacks.roots)
    }

    @Test
    fun `adding an add-on from Settings returns to Home's root`() {
        val navigator = navigator()
        navigator.select(TopDestination.Settings)
        navigator.openSetup()
        assertEquals(listOf(Home, Settings, Setup), home.toList())

        navigator.openHome()
        assertEquals(listOf(Home), home.toList())
        assertEquals(Home, navigator.stacks.current)
    }
}
