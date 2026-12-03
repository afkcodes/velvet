package codes.afk.velvet.feature.detail

import app.cash.turbine.test
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.testing.watchedTitle
import codes.afk.velvet.core.ui.sources.key
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Resume keeps the release the video was playing: a remux the viewer chose in the sources, where Play now picks a
 * WEB-DL, is the one Resume starts, the one the page gets ready and the one its sources mark; Play, and a Resume whose
 * release is gone, start Play's pick.
 */
@OptIn(ExperimentalCoroutinesApi::class) // the test scheduler is moved past the page's wait
class DetailResumeReleaseViewModelTest : DetailViewModelTestBase() {
    // Play ranks the WEB-DL first; the remux is the second row of AIOStreams' answer.
    private val everything = results(answered(aio, webHd, remux), answered(torrentio, slow))

    private fun Stream.link(): String = (source as StreamSource.Url).url

    private fun TestScope.stay(ms: Long) {
        testScheduler.advanceTimeBy(ms)
        testScheduler.runCurrent()
    }

    private suspend fun stoppedInTheRemux() {
        progress.record("tt1", watchedTitle("tt1"), 40.minutes, 167.minutes)
        choices.rememberRelease("tt1", playedReleaseOf(releaseOf(aio, 1, remux, null)))
    }

    @Test
    fun `Resume starts the release the video last played on, though Play picks another`() = runTest {
        showing(movie())
        stoppedInTheRemux()
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            val shown = page()
            assertEquals("Resume", shown.play?.label)

            model.onPlay()

            assertEquals(Starting.Open("tt1", resume = true), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `a Resume whose release the add-ons no longer offer starts Play's pick`() = runTest {
        showing(movie())
        stoppedInTheRemux()
        answering("tt1", results(answered(aio, webHd), answered(torrentio, slow)))
        val model = viewModel()

        model.state.test {
            page()
            model.onPlay()

            assertEquals(Starting.Open("tt1", resume = true), page().starting)
            assertSame(webHd, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `Play on a video it hasn't begun starts Play's pick, whatever release it played on before`() = runTest {
        showing(movie())
        choices.rememberRelease("tt1", playedReleaseOf(releaseOf(aio, 1, remux, null)))
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            assertEquals("Play", page().play?.label)
            model.onPlay()

            assertEquals(Starting.Open("tt1", resume = false), page().starting)
            assertSame(webHd, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `the page gets the release Resume starts ready, and its sources mark it`() = runTest {
        showing(movie())
        stoppedInTheRemux()
        answering("tt1", everything)

        viewModel().state.test {
            val rows = page().found.rows
            assertEquals(listOf(releaseOf(aio, 1, remux, null).key), rows.filter { it.isPick }.map { it.key })

            stay(WARM_AFTER_MILLIS)

            assertEquals(remux.link(), warmer.asked.single().request.url)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
