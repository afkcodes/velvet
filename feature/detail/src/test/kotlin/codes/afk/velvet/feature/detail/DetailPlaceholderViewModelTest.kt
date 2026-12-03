package codes.afk.velvet.feature.detail

import app.cash.turbine.test
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.data.toChosen
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The title page after the player found that a release opens only a placeholder clip. */
@OptIn(ExperimentalCoroutinesApi::class) // the test scheduler is moved past the page's wait
class DetailPlaceholderViewModelTest : DetailViewModelTestBase() {
    private val everything = results(answered(aio, webHd, remux), answered(torrentio, slow))

    private fun isPlaceholder(stream: Stream, position: Int) =
        placeholders.add(
            releaseOf(aio, position, stream, null).toChosen("tt1", "Dune", PlaybackPreferences()),
            30.seconds,
        )

    @Test
    fun `Play passes over it for the next, which the sources mark, and they keep their order`() = runTest {
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            assertEquals(0, page().found.rows.indexOfFirst { it.isPick })

            isPlaceholder(webHd, position = 0)

            val rows = page().found.rows
            assertEquals(listOf("1080p", "Atmos"), rows[0].badges)
            assertEquals(1, rows.indexOfFirst { it.isPick })
            model.onPlay()
            assertEquals(Starting.Open("tt1"), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
            assertFalse(checkNotNull(holder.get("tt1")).byHand)
        }
    }

    @Test
    fun `Play's warm-up gets the next one ready`() = runTest {
        showing(movie())
        answering("tt1", everything)
        isPlaceholder(webHd, position = 0)

        viewModel().state.test {
            page()
            testScheduler.advanceTimeBy(WARM_AFTER_MILLIS)
            testScheduler.runCurrent()

            assertEquals(
                (remux.source as codes.afk.velvet.core.model.StreamSource.Url).url,
                warmer.asked.single().request.url,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `Resume passes over it too`() = runTest {
        showing(movie())
        progress.record("tt1", watchedTitle("tt1"), 40.minutes, 167.minutes)
        choices.rememberRelease("tt1", playedReleaseOf(releaseOf(aio, 0, webHd, null)))
        isPlaceholder(webHd, position = 0)
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            page()
            model.onPlay()

            assertEquals(Starting.Open("tt1", resume = true), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `choosing it from the sources starts it, as the viewer's own choice`() = runTest {
        showing(movie())
        answering("tt1", everything)
        isPlaceholder(webHd, position = 0)
        val model = viewModel()

        model.state.test {
            model.onChooseSource(page().found.rows.first().key)

            assertEquals(Starting.Open("tt1"), page().starting)
            val chosen = checkNotNull(holder.get("tt1"))
            assertSame(webHd, chosen.stream)
            assertTrue(chosen.byHand)
        }
    }
}
