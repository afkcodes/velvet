package codes.afk.velvet.feature.detail

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.StreamSource
import codes.afk.velvet.core.playback.WarmDepth
import codes.afk.velvet.core.playback.Warmed
import codes.afk.velvet.core.testing.WarmAsked
import codes.afk.velvet.core.testing.watchedTitle
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The title page gets what Play starts ready once the viewer has stayed on it, and Play passes over a release that
 * turned out dead, before the tap.
 */
@OptIn(ExperimentalCoroutinesApi::class) // the test scheduler is moved past the page's wait
class DetailWarmingViewModelTest : DetailViewModelTestBase() {
    private val everything = results(answered(aio, webHd, remux), answered(torrentio, slow))

    private fun Stream.link(): String = (source as StreamSource.Url).url

    private fun TestScope.stay(ms: Long) {
        testScheduler.advanceTimeBy(ms)
        testScheduler.runCurrent()
    }

    private suspend fun ReceiveTurbine<DetailUiState>.rows() = page().found.rows

    @Test
    fun `once the viewer has stayed 2 s, Play's release is got ready from where Play starts, not before`() = runTest {
        showing(movie())
        progress.record("tt1", watchedTitle("tt1"), 40.minutes, 167.minutes)
        answering("tt1", everything)

        viewModel().state.test {
            page()
            stay(WARM_AFTER_MILLIS - 1)
            assertEquals(emptyList<WarmAsked>(), warmer.asked)

            stay(1)

            val asked = warmer.asked.single()
            assertEquals(webHd.link(), asked.request.url)
            assertEquals(40.minutes.inWholeMilliseconds, asked.request.startPositionMs)
            assertEquals(WarmDepth.Start, asked.depth)
            assertFalse("the title page's warm-up never runs beside a player", asked.besidePlayer)
            assertEquals(listOf("tt1"), subtitles.requests.filter { it == "tt1" }.distinct())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `on a metered network it gets the link, header and index ready, no media`() = runTest {
        network.metered.value = true
        showing(movie())
        answering("tt1", everything)

        viewModel().state.test {
            page()
            stay(WARM_AFTER_MILLIS)

            assertEquals(listOf(WarmDepth.Index), warmer.asked.map(WarmAsked::depth))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a release a debrid service must download first is never opened ahead`() = runTest {
        showing(movie())
        answering("tt1", results(answered(torrentio, slow)))

        viewModel().state.test {
            page()
            stay(WARM_AFTER_MILLIS)

            assertEquals(emptyList<WarmAsked>(), warmer.asked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a newer Play target replaces what was got ready`() = runTest {
        showing(movie())
        answering("tt1", everything)

        viewModel().state.test {
            page()
            stay(WARM_AFTER_MILLIS)
            progress.record("tt1", watchedTitle("tt1"), 25.minutes, 167.minutes)
            stay(0)

            assertEquals(listOf(0L, 25.minutes.inWholeMilliseconds), warmer.asked.map { it.request.startPositionMs })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a refused release is passed over, the next that qualifies is got ready, and Play starts it`() = runTest {
        warmer.answer = { if (it.url == webHd.link()) Warmed.Refused else Warmed.Ready }
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            val before = rows().map { it.key }
            stay(WARM_AFTER_MILLIS)

            assertEquals(listOf(webHd.link(), remux.link()), warmer.asked.map { it.request.url })
            val rows = rows()
            assertEquals("the sources keep their order", before, rows.map { it.key })
            assertEquals(listOf(false, true, false), rows.map { it.isPick })

            model.onPlay()
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a silent release is passed over too, but never for one a service must download first`() = runTest {
        warmer.answer = { Warmed.Silent }
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            page()
            stay(WARM_AFTER_MILLIS)

            assertEquals(listOf(webHd.link(), remux.link()), warmer.asked.map { it.request.url })
            model.onPlay()
            // With every ready release silent, Play keeps to the first: never the one a service must download first.
            assertSame(webHd, checkNotNull(holder.get("tt1")).stream)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `a release that only failed on the way, or wasn't stored, is kept by Play`() = runTest {
        warmer.answer = { Warmed.Failed }
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            page()
            stay(WARM_AFTER_MILLIS)
            model.onPlay()

            assertEquals(1, warmer.asked.size)
            assertSame(webHd, checkNotNull(holder.get("tt1")).stream)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
