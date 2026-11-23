package codes.afk.velvet.core.data

import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakeProgressRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.FixedClock
import codes.afk.velvet.core.testing.watchedTitle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: the host's work runs where the test can see it
class CardMenuHostTest {
    private val clock = FixedClock()
    private val watchlist = FakeWatchlistRepository(clock)
    private val actions = CardActions(FakeProgressRepository(clock), watchlist, FakeMetaRepository(), clock)
    private val movie = watchedTitle("tt1")

    @Test
    fun `a long press opens the menu of the card, and dismissing closes it`() =
        runTest(UnconfinedTestDispatcher()) {
            val host = CardMenuHost(actions, backgroundScope)
            assertNull(host.menu.value)

            host.open(CardSubject(movie))
            assertEquals(movie, host.menu.value?.title)
            assertTrue(host.menu.value!!.actions.isNotEmpty())

            host.dismiss()
            assertNull(host.menu.value)
        }

    @Test
    fun `choosing an edit closes the menu and does it`() =
        runTest(UnconfinedTestDispatcher()) {
            val host = CardMenuHost(actions, backgroundScope)
            host.open(CardSubject(movie))

            host.choose(CardAction.AddToList(movie))

            assertNull(host.menu.value)
            assertEquals(listOf("tt1"), watchlist.items.first().map { it.id })
        }

    @Test
    fun `choosing a navigation only closes the menu`() =
        runTest(UnconfinedTestDispatcher()) {
            val host = CardMenuHost(actions, backgroundScope)
            host.open(CardSubject(movie))

            host.choose(CardAction.GoToTitle(ContentType.Movie, "tt1"))

            assertNull(host.menu.value)
            assertTrue(watchlist.items.first().isEmpty())
        }
}
