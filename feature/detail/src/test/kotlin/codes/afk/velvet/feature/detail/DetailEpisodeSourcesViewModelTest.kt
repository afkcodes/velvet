package codes.afk.velvet.feature.detail

import app.cash.turbine.test
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Video
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Choosing the release of any episode of a series: the sources of that episode, started with the one chosen. */
class DetailEpisodeSourcesViewModelTest : DetailViewModelTestBase() {
    private fun model() = viewModel(ContentType.Series, "tt5")

    private fun seriesAnswers() {
        showing(series())
        answering("tt5:1:1", results(answered(aio, webHd)))
        answering("tt5:2:3", results(answered(aio, remux, webHd), answered(torrentio, slow)))
    }

    @Test
    fun `an episode's sources are its own, named for it, and Play's target stays`() = runTest {
        seriesAnswers()
        val model = model()

        model.state.test {
            assertEquals("S1 · E1 · Episode title 1.1", page().sources.subject)

            model.onSourcesOf("tt5:2:3")

            val shown = page()
            assertEquals("tt5:2:3", shown.sources.videoId)
            assertEquals("S2 · E3 · Episode title 2.3", shown.sources.subject)
            assertEquals(3, shown.found.found)
            assertEquals("tt5:1:1", shown.play?.videoId)
        }
    }

    @Test
    fun `while an episode's releases are on their way the sheet is looking, never showing another's`() = runTest {
        showing(series())
        answering("tt5:1:1", results(answered(aio, webHd)))
        streams.respond("tt5:2:3", flow { awaitCancellation() })
        val model = model()

        model.state.test {
            assertEquals(1, page().found.found)

            model.onSourcesOf("tt5:2:3")

            assertEquals(SourcesContent.Searching, page().sources.content)
        }
    }

    @Test
    fun `choosing a release plays that episode with it, not what Play would start`() = runTest {
        seriesAnswers()
        progress.record("tt5:2:3", seriesProgress("tt5:2:3", 18.minutes).title, 18.minutes, 50.minutes)
        val model = model()

        model.state.test {
            // The viewer stopped in S2 E3, so Play resumes that; the episode asked for is S1 E1.
            model.onSourcesOf("tt5:1:1")
            model.onChooseSource(page().found.rows.single().key)

            assertEquals(Starting.Open("tt5:1:1"), page().starting)
            assertSame(webHd, checkNotNull(holder.get("tt5:1:1")).stream)
            assertEquals("Severance", checkNotNull(holder.get("tt5:1:1")).title)
            // The player is opened for that video, and takes its resume position from that video's own progress.
            assertNull(holder.get("tt5:2:3"))
        }
    }

    @Test
    fun `choosing the second row of an episode starts it, not the pick`() = runTest {
        seriesAnswers()
        val model = model()

        model.state.test {
            model.onSourcesOf("tt5:2:3")
            val second = page().found.rows[1]
            assertFalse(second.isPick)

            model.onChooseSource(second.key)

            assertEquals(Starting.Open("tt5:2:3"), page().starting)
            assertSame(webHd, checkNotNull(holder.get("tt5:2:3")).stream)
        }
    }

    @Test
    fun `closing the sheet gives the Sources button back to what Play plays`() = runTest {
        seriesAnswers()
        val model = model()

        model.state.test {
            model.onSourcesOf("tt5:2:3")
            assertEquals("tt5:2:3", page().sources.videoId)

            model.onSourcesOf(null)

            val shown = page()
            assertEquals("tt5:1:1", shown.sources.videoId)
            assertEquals("S1 · E1 · Episode title 1.1", shown.sources.subject)
            assertEquals(1, shown.found.found)
        }
    }

    @Test
    fun `an episode no add-on answers for fails in the sheet, and Try again asks again`() = runTest {
        showing(series())
        answering("tt5:1:1", results(answered(aio, webHd)))
        answering("tt5:2:3", results(failed(aio), failed(torrentio)))
        val model = model()

        model.state.test {
            model.onSourcesOf("tt5:2:3")
            assertTrue(page().sources.content is SourcesContent.Failed)

            answering("tt5:2:3", results(answered(aio, remux)))
            model.retry()
            assertEquals(1, page().found.found)
        }
    }

    @Test
    fun `an episode with nothing playable says none found`() = runTest {
        showing(series())
        answering("tt5:1:1", results(answered(aio, webHd)))
        answering("tt5:2:3", results(answered(aio)))
        val model = model()

        model.state.test {
            model.onSourcesOf("tt5:2:3")
            assertTrue(page().sources.content is SourcesContent.NoneFound)
        }
    }

    @Test
    fun `moving from episode to episode keeps one request open, not one for each`() = runTest {
        showing(series())
        val open = AtomicInteger()
        for (id in listOf("tt5:1:1", "tt5:1:2", "tt5:1:3", "tt5:2:1")) {
            streams.respond(
                id,
                flow<StreamResults> {
                        emit(results(answered(aio, webHd)))
                        awaitCancellation()
                    }
                    .onStart { open.incrementAndGet() }
                    .onCompletion { open.decrementAndGet() },
            )
        }
        val model = model()

        model.state.test {
            expectMostRecentItem()
            for (id in listOf("tt5:1:2", "tt5:1:3", "tt5:2:1")) {
                model.onSourcesOf(id)
                expectMostRecentItem()
                // Play's own (S1 E1) and the one asked for: never an earlier one still held.
                assertEquals(2, open.get())
            }
            model.onSourcesOf(null)
            expectMostRecentItem()
            assertEquals(1, open.get())
        }
    }

    @Test
    fun `a special is named Special and its number`() = runTest {
        val special = Video("tt5:0:1", "", 0, 1, null, null, null)
        showing(series(extra = listOf(special)))
        answering("tt5:0:1", results(answered(aio, webHd)))
        answering("tt5:1:1", results(answered(aio, webHd)))
        val model = model()

        model.state.test {
            model.onSourcesOf("tt5:0:1")
            assertEquals("Special 1", page().sources.subject)
        }
    }
}
