package codes.afk.velvet

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.navigation.Backup
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Library
import codes.afk.velvet.core.navigation.PersonPage
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Search
import codes.afk.velvet.core.navigation.Settings
import codes.afk.velvet.core.navigation.Setup
import codes.afk.velvet.core.ui.TopDestination
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationTest {
    private val player = Player("movie", "tt1", "Dune")

    private fun stack(vararg keys: NavKey) = NavBackStack(*keys)

    @Test
    fun `a title's page opens over what led to it, once however often it is tapped`() {
        val stack = stack(Home)

        TvNavigator(stack).openDetail(ContentType.Movie, "tt1")
        TvNavigator(stack).openDetail(ContentType.Movie, "tt1")

        assertEquals(listOf(Home, Detail("movie", "tt1")), stack.toList())
    }

    @Test
    fun `a title's page opens the player over itself, and another title's page over that`() {
        val stack = stack(Home, Detail("series", "tt5"))
        val navigator = TvNavigator(stack)

        navigator.openPlayer("series", "tt5:2:3", "Severance")

        assertEquals(listOf(Home, Detail("series", "tt5"), Player("series", "tt5:2:3", "Severance")), stack.toList())

        navigator.back()
        navigator.openDetail(ContentType.Movie, "tt9")
        assertEquals(listOf(Home, Detail("series", "tt5"), Detail("movie", "tt9")), stack.toList())
    }

    @Test
    fun `a person's page opens over the title's, once, and a title of theirs over that`() {
        val stack = stack(Home, Detail("movie", "tt1"))
        val navigator = TvNavigator(stack)
        val person = PersonPage(7, "An Actor", "https://img.example.net/seven.jpg")

        navigator.push(person)
        navigator.push(person)
        navigator.openDetail(ContentType.Series, "tt9")

        assertEquals(
            listOf(Home, Detail("movie", "tt1"), person, Detail("series", "tt9")),
            stack.toList(),
        )
        navigator.back()
        navigator.back()
        assertEquals(listOf(Home, Detail("movie", "tt1")), stack.toList())
    }

    @Test
    fun `Play pressed twice quickly opens the player once`() {
        val stack = stack(Home, Detail("movie", "tt1"))

        TvNavigator(stack).openPlayer("movie", "tt1", "Dune")
        TvNavigator(stack).openPlayer("movie", "tt1", "Dune")

        assertEquals(listOf(Home, Detail("movie", "tt1"), player), stack.toList())
    }

    @Test
    fun `another release from the player goes back to the title's page under it, on the sources of what was playing`() {
        val episode = Player("series", "tt5:2:3", "Severance")
        val stack = stack(Home, Detail("series", "tt5", cover = "https://img.example.net/tt5.jpg"), episode)

        TvNavigator(stack).chooseAnother(episode)

        assertEquals(
            listOf(Home, Detail("series", "tt5", cover = "https://img.example.net/tt5.jpg", sources = "tt5:2:3")),
            stack.toList(),
        )
    }

    @Test
    fun `another release from a player opened straight from Home opens the title's page on its sources`() {
        val stack = stack(Home, player)

        TvNavigator(stack).chooseAnother(player)

        assertEquals(listOf(Home, Detail("movie", "tt1", sources = "tt1")), stack.toList())
    }

    @Test
    fun `pushing the screen that is already on top does nothing`() {
        val stack = stack(Home)

        stack.push(Detail("movie", "tt1"))
        stack.push(Detail("movie", "tt1"))

        assertEquals(listOf(Home, Detail("movie", "tt1")), stack.toList())
    }

    @Test
    fun `the tab bar needs two places to go and a tab under it`() {
        val one = persistentListOf(TopDestination.Home)
        val three = persistentListOf(TopDestination.Home, TopDestination.Search, TopDestination.Library)
        assertFalse("hidden until Search and Library exist", showsTabBar(one, Home))
        assertTrue(showsTabBar(three, Home))
        assertFalse("not over the player", showsTabBar(three, player))
        assertFalse("not over Settings, which Home's top row opens", showsTabBar(three, Settings))
        assertFalse(showsTabBar(three, null))
    }

    @Test
    fun `choosing a tab puts it over Home`() {
        val stack = stack(Home)

        stack.select(TopDestination.Library)

        assertEquals(listOf(Home, Library), stack.toList())
    }

    @Test
    fun `choosing another page replaces the page, so Back always reaches Home`() {
        val stack = stack(Home, Library)

        stack.select(TopDestination.Settings)
        assertEquals(listOf(Home, Settings), stack.toList())

        stack.select(TopDestination.Search)
        assertEquals(listOf(Home, Search), stack.toList())
    }

    @Test
    fun `choosing Home from another page leaves Home alone in the stack`() {
        val stack = stack(Home, Settings)

        stack.select(TopDestination.Home)

        assertEquals(listOf(Home), stack.toList())
    }

    @Test
    fun `choosing the page already shown does nothing`() {
        val stack = stack(Home, Library)

        stack.select(TopDestination.Library)

        assertEquals(listOf(Home, Library), stack.toList())
    }

    @Test
    fun `a page that is only a tab of Home leads nowhere on the phone`() {
        val stack = stack(Home, Library)

        stack.select(TopDestination.Movies)

        assertEquals(listOf(Home, Library), stack.toList())
    }

    @Test
    fun `only the three tabs show the tab bar`() {
        assertEquals(TopDestination.Search, Search.topDestination())
        assertEquals(TopDestination.Home, Home.topDestination())
        assertEquals(TopDestination.Library, Library.topDestination())
        assertEquals(null, Settings.topDestination())
        assertEquals(null, Detail("movie", "tt1").topDestination())
        assertEquals(null, player.topDestination())
    }

    @Test
    fun `on TV Settings opens over the first Setup, Back returns and an add-on takes the app to Home`() {
        val stack = stack(Setup())
        val navigator = TvNavigator(stack)
        assertTrue(navigator.isFirstRun)

        navigator.push(Settings)
        assertEquals(listOf(Setup(), Settings), stack.toList())
        navigator.back()
        assertEquals(listOf(Setup()), stack.toList())

        navigator.push(Settings)
        navigator.followAddons(hasAddons = true)
        assertEquals(listOf(Home), stack.toList())
        assertFalse(navigator.isFirstRun)
    }

    @Test
    fun `on TV restoring from Setup opens the Backup page over it, and a restore ends at Home`() {
        val stack = stack(Setup())
        val navigator = TvNavigator(stack)

        navigator.push(Backup(restore = true))
        assertEquals(listOf(Setup(), Backup(restore = true)), stack.toList())

        navigator.followAddons(hasAddons = true)
        navigator.openHome()
        assertEquals(listOf(Home), stack.toList())
    }

    @Test
    fun `on TV the Backup page opens over Settings and Back returns to it`() {
        val stack = stack(Home, Settings)
        val navigator = TvNavigator(stack)

        navigator.push(Backup())
        assertEquals(listOf(Home, Settings, Backup()), stack.toList())
        navigator.back()
        assertEquals(listOf(Home, Settings), stack.toList())
    }

    @Test
    fun `on TV an add-on that arrives while Setup is on screen leaves it for Continue`() {
        val stack = stack(Setup())
        TvNavigator(stack).followAddons(hasAddons = true)
        assertEquals(listOf(Setup()), stack.toList())
    }

    @Test
    fun `Setup opened to add another add-on is not the first run`() {
        val stack = stack(Home, Settings)
        val navigator = TvNavigator(stack)
        navigator.openSetup()
        assertEquals(listOf(Home, Settings, Setup(another = true)), stack.toList())
        assertFalse(navigator.isFirstRun)
        navigator.followAddons(hasAddons = true)
        assertEquals(listOf(Home, Settings, Setup(another = true)), stack.toList())
    }
}
