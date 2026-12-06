package codes.afk.velvet.feature.detail

import app.cash.turbine.test
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Play and Resume start from the releases the page already holds, ranked while it was shown: the add-ons are not asked
 * again, so nothing is fetched, read or ranked a second time for the start.
 */
class DetailHeldSourcesViewModelTest : DetailViewModelTestBase() {
    private val everything = results(answered(aio, webHd, remux), answered(torrentio, slow))

    @Test
    fun `Play starts from the page's releases without asking the add-ons again`() = runTest {
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            assertEquals(3, page().found.found)

            model.onPlay()

            assertEquals(Starting.Open("tt1"), page().starting)
            assertSame(webHd, checkNotNull(holder.get("tt1")).stream)
        }
        assertEquals(listOf(ContentType.Movie to "tt1"), streams.requests)
    }

    @Test
    fun `Resume starts from the page's releases without asking the add-ons again`() = runTest {
        showing(movie())
        progress.record("tt1", watchedTitle("tt1"), 40.minutes, 167.minutes)
        choices.rememberRelease("tt1", playedReleaseOf(releaseOf(aio, 1, remux, null)))
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            assertEquals("Resume", page().play?.label)

            model.onPlay()

            assertEquals(Starting.Open("tt1", resume = true), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
        }
        assertEquals(listOf(ContentType.Movie to "tt1"), streams.requests)
    }
}
