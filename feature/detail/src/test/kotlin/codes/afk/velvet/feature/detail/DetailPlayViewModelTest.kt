package codes.afk.velvet.feature.detail

import app.cash.turbine.test
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.ConnectionSpeed
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.Transport
import codes.afk.velvet.core.testing.subtitle
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceStall
import codes.afk.velvet.core.ui.sources.SourceStatus
import codes.afk.velvet.core.ui.sources.SourcesContent
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Play picks the best source by itself; the sources list shows the same order with the pick first. */
@OptIn(ExperimentalCoroutinesApi::class) // the test scheduler is moved past "Still looking"
class DetailPlayViewModelTest : DetailViewModelTestBase() {
    private val everything = results(answered(aio, webHd, remux), answered(torrentio, slow))

    @Test
    fun `the sources of what Play plays are asked for while the page is shown, and make its badges`() = runTest {
        showing(movie())
        answering("tt1", everything)
        withCaptions()

        viewModel().state.test {
            val shown = page()
            assertEquals(listOf("4K", "Dolby Vision", "Atmos", "CC"), shown.badges)
            assertEquals(3, shown.found.found)
            assertEquals("Dune: Part Two", shown.sources.subject)
        }
        assertEquals(listOf(ContentType.Movie to "tt1"), streams.requests)
    }

    @Test
    fun `Play hands the first row's release to the player and opens it, once`() = runTest {
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            val pick = page().found.rows.first()
            assertTrue(pick.isPick)
            assertEquals(SourceStatus.Ready, pick.status)

            model.onPlay()

            assertEquals(Starting.Open("tt1"), page().starting)
            val chosen = checkNotNull(holder.get("tt1"))
            assertSame(webHd, chosen.stream)
            assertEquals("Dune: Part Two", chosen.title)

            model.onStartHandled()
            assertNull(page().starting)
        }
    }

    @Test
    fun `the preferred quality reorders the sources, and Play follows the new first row`() = runTest {
        preferences.update { it.copy(playback = PlaybackPreferences(quality = PreferredQuality.Uhd)) }
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            assertEquals(listOf("4K", "Dolby Vision", "Atmos"), page().found.rows.first().badges)

            model.onPlay()
            assertEquals(Starting.Open("tt1"), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `on a slow connection the release it carries comes first and Play starts it, and the remux may stall`() =
        runTest {
            preferences.update { it.copy(playback = PlaybackPreferences(quality = PreferredQuality.Uhd)) }
            speeds.speed.value = ConnectionSpeed(Transport.Wifi, 25_000_000)
            showing(movie())
            answering("tt1", everything)
            val model = viewModel()

            model.state.test {
                val rows = page().found.rows
                assertEquals(listOf("1080p", "Atmos"), rows.first().badges)
                assertNull(rows.first().stall)
                // 78.9 GB over the film's 167 minutes is about 63 Mb/s.
                assertEquals(SourceStall(needsMbps = 63, givesMbps = 25), rows[1].stall)

                model.onPlay()
                assertEquals(Starting.Open("tt1"), page().starting)
                assertSame(webHd, checkNotNull(holder.get("tt1")).stream)
            }
        }

    @Test
    fun `Play pressed before any source arrives waits for the first, then starts it`() = runTest {
        showing(movie())
        val arriving = MutableStateFlow<StreamResults?>(null)
        streams.respond("tt1", arriving.filterNotNull())
        val model = viewModel()

        model.state.test {
            assertEquals(SourcesContent.Searching, page().sources.content)

            model.onPlay()
            assertEquals(Starting.Finding("tt1"), page().starting)
            assertNull(holder.get("tt1"))

            arriving.value = results(answered(aio, remux), pending = listOf(torrentio))

            assertEquals(Starting.Open("tt1"), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `with nothing playable anywhere Play says Nothing to play, and Try again asks again`() = runTest {
        showing(movie())
        answering("tt1", results(answered(aio), failed(torrentio)))
        val model = viewModel()

        model.state.test {
            assertEquals(PlayStatus.NothingToPlay, page().play?.status)
            // Nothing to start: the state is as it was (no start under way), and the player is handed nothing.
            model.onPlay()
            assertNull(holder.get("tt1"))

            answering("tt1", everything)
            model.retry()
            assertEquals(PlayStatus.Ready, page().play?.status)
        }
    }

    @Test
    fun `an episode no add-on has says so until dismissed`() = runTest {
        showing(series())
        answering("tt5:1:3", results(answered(aio)))
        val model = viewModel(ContentType.Series, "tt5")

        model.state.test {
            model.onPlayEpisode("tt5:1:3")
            assertEquals(Starting.NothingToPlay("tt5:1:3"), page().starting)

            model.onStartHandled()
            assertNull(page().starting)
        }
    }

    @Test
    fun `a search that takes long says Still looking`() = runTest {
        showing(movie())
        streams.respond("tt1", flow { awaitCancellation() })
        val model = viewModel()

        model.state.test {
            model.onPlay()
            assertEquals(PlayStatus.Finding(slow = false), page().play?.status)

            main.dispatcher.scheduler.advanceTimeBy(STILL_LOOKING_MILLIS + 1)
            assertEquals(PlayStatus.Finding(slow = true), page().play?.status)
        }
    }

    @Test
    fun `Resume plays the episode under way with its own best release, resuming without a second question`() = runTest {
        showing(series())
        progress.record("tt5:2:3", seriesProgress("tt5:2:3", 18.minutes).title, 18.minutes, 50.minutes)
        answering("tt5:2:3", results(answered(aio, remux)))
        val model = viewModel(ContentType.Series, "tt5")

        model.state.test {
            assertEquals("Resume", page().play?.label)

            model.onPlay()

            assertEquals(Starting.Open("tt5:2:3", resume = true), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt5:2:3")).stream)
            assertEquals("Severance", checkNotNull(holder.get("tt5:2:3")).title)
        }
        assertEquals(listOf(ContentType.Series to "tt5:2:3"), streams.requests)
    }

    @Test
    fun `an episode with a saved place opens the player to ask, not to resume`() = runTest {
        showing(series())
        progress.record("tt5:1:2", seriesProgress("tt5:1:2", 10.minutes).title, 10.minutes, 50.minutes)
        answering("tt5:1:2", results(answered(aio, webHd)))
        val model = viewModel(ContentType.Series, "tt5")

        model.state.test {
            model.onPlayEpisode("tt5:1:2")

            assertEquals(Starting.Open("tt5:1:2", resume = false), page().starting)
        }
    }

    @Test
    fun `a source chosen for a video with a saved place opens the player to ask, not to resume`() = runTest {
        showing(movie())
        progress.record("tt1", codes.afk.velvet.core.testing.watchedTitle("tt1"), 40.minutes, 167.minutes)
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            val shown = page()
            assertEquals("Resume", shown.play?.label)

            model.onChooseSource(shown.found.rows[1].key)

            assertEquals(Starting.Open("tt1", resume = false), page().starting)
        }
    }

    @Test
    fun `an episode plays with its own best release, asked for when it is tapped`() = runTest {
        showing(series())
        answering("tt5:1:2", results(answered(torrentio, slow), answered(aio, webHd)))
        val model = viewModel(ContentType.Series, "tt5")

        model.state.test {
            model.onPlayEpisode("tt5:1:2")

            assertEquals(Starting.Open("tt5:1:2"), page().starting)
            assertSame(webHd, checkNotNull(holder.get("tt5:1:2")).stream)
        }
        assertEquals(listOf(ContentType.Series to "tt5:1:1", ContentType.Series to "tt5:1:2"), streams.requests)
    }

    @Test
    fun `choosing a row starts that release instead of the pick`() = runTest {
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            val second = page().found.rows[1]
            assertFalse(second.isPick)

            model.onChooseSource(second.key)

            assertEquals(Starting.Open("tt1"), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `Choose another opens on the sources of the video that was playing, then Play's once closed`() = runTest {
        showing(series())
        answering("tt5:2:2", results(answered(aio, remux)))
        answering("tt5:1:1", results(answered(aio, webHd)))
        val model = viewModel(ContentType.Series, "tt5", Opening(sourcesFor = "tt5:2:2"))

        model.state.test {
            val shown = page()
            assertEquals("S2 · E2 · Episode title 2.2", shown.sources.subject)
            model.onChooseSource(shown.found.rows.single().key)
            assertEquals(Starting.Open("tt5:2:2"), page().starting)
            assertSame(remux, checkNotNull(holder.get("tt5:2:2")).stream)

            model.onSourcesOf(null)
            assertEquals("S1 · E1 · Episode title 1.1", page().sources.subject)
        }
    }

    @Test
    fun `Start over forgets where the viewer stopped and plays from the start`() = runTest {
        showing(movie())
        progress.record("tt1", codes.afk.velvet.core.testing.watchedTitle("tt1"), 40.minutes, 167.minutes)
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            assertEquals("Resume", page().play?.label)

            model.onAction(TitleAction.StartOver("tt1"))

            assertEquals(Starting.Open("tt1"), page().starting)
            assertNull(progress.progress("tt1").first())
            assertSame(webHd, checkNotNull(holder.get("tt1")).stream)
        }
    }

    @Test
    fun `a row that is gone starts nothing`() = runTest {
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            model.onChooseSource("not-a-row")
            assertNull(page().starting)
        }
        assertNull(holder.get("tt1"))
    }

    @Test
    fun `a filter shows the rows of its resolution`() = runTest {
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            model.onSourceFilter(SourceFilter.Only(Resolution.FullHd))

            val found = page().found
            assertEquals(listOf(listOf("1080p", "Atmos")), found.rows.map { it.badges })
            assertTrue(found.filters.single { it.label == "1080p" }.selected)
        }
    }

    @Test
    fun `the release goes to the player with its subtitles and the languages chosen in Settings`() = runTest {
        preferences.update {
            it.copy(playback = PlaybackPreferences(audioLanguage = "ja", subtitleLanguage = "en"))
        }
        val own = subtitle("eng")
        val subtitled = webHd.copy(subtitles = listOf(own))
        showing(movie())
        answering("tt1", results(answered(aio, subtitled)))
        val model = viewModel()

        model.state.test {
            model.onPlay()
            expectMostRecentItem()
        }

        val chosen = checkNotNull(holder.get("tt1"))
        assertEquals(listOf(own), chosen.subtitles)
        assertEquals(listOf("jpn", "ja"), chosen.preferredAudioLanguages)
        assertEquals(listOf("eng", "en"), chosen.preferredSubtitleLanguages)
    }

    @Test
    fun `with subtitles off no subtitle language is preferred`() = runTest {
        preferences.update { it.copy(playback = PlaybackPreferences(subtitles = SubtitleMode.Off)) }
        showing(movie())
        answering("tt1", everything)
        val model = viewModel()

        model.state.test {
            model.onPlay()
            expectMostRecentItem()
        }

        assertEquals(emptyList<String>(), checkNotNull(holder.get("tt1")).preferredSubtitleLanguages)
    }

    @Test
    fun `when every add-on failed, trying again asks them again`() = runTest {
        showing(movie())
        answering("tt1", results(failed(aio), failed(torrentio)))
        val model = viewModel()

        model.state.test {
            assertTrue(page().sources.content is SourcesContent.Failed)

            answering("tt1", everything)
            model.retry()

            assertEquals(3, page().found.found)
        }
        assertEquals(2, streams.requests.size)
    }

    @Test
    fun `no link or add-on address ever reaches the page's state`() = runTest {
        showing(movie())
        answering("tt1", everything)

        viewModel().state.test {
            val text = page().toString()
            assertFalse(text.contains("cdn.example.net"))
            assertFalse(text.contains("fake"))
        }
    }
}
