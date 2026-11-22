package codes.afk.velvet

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.navigation.Streams
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigationTest {
    private val streams = Streams("movie", "tt1", "Dune")
    private val player = Player("movie", "tt1", "Dune")

    private fun stack(vararg keys: NavKey) = NavBackStack(*keys)

    @Test
    fun `choosing a release opens the player over the list`() {
        val stack = stack(Home, streams)

        stack.openPlayer(streams)

        assertEquals(listOf(Home, streams, player), stack.toList())
    }

    @Test
    fun `choosing twice quickly opens the player once`() {
        val stack = stack(Home, streams)

        stack.openPlayer(streams)
        stack.openPlayer(streams)

        assertEquals(listOf(Home, streams, player), stack.toList())
    }

    @Test
    fun `another release from the player goes back to the list under it`() {
        val stack = stack(Home, streams, player)

        stack.chooseAnother(player)

        assertEquals(listOf(Home, streams), stack.toList())
    }

    @Test
    fun `another release from a player opened straight from Home puts the list in its place`() {
        val stack = stack(Home, player)

        stack.chooseAnother(player)

        assertEquals(listOf(Home, streams), stack.toList())
    }

    @Test
    fun `pushing the screen that is already on top does nothing`() {
        val stack = stack(Home)

        stack.push(streams)
        stack.push(streams)

        assertEquals(listOf(Home, streams), stack.toList())
    }
}
