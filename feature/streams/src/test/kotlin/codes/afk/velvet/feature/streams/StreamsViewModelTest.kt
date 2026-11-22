package codes.afk.velvet.feature.streams

import app.cash.turbine.test
import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.MainDispatcherRule
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.subtitle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher: every emission is seen, none is conflated away
class StreamsViewModelTest {
    @get:Rule val main = MainDispatcherRule(UnconfinedTestDispatcher())

    private val repository = FakeStreamRepository()
    private val meta = FakeMetaRepository()
    private val holder = ChosenStreamHolder()
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val request = StreamsRequest(ContentType.Series, "tt5:2:3", "Severance")

    private val preferences = FakePreferencesRepository()

    private fun viewModel() = StreamsViewModel(request, repository, VideoInfoLoader(meta), holder, preferences)

    private fun answer(vararg streams: Stream) =
        StreamResults(
            AddonResponses(listOf(AddonResponse(aio, Outcome.Success(streams.toList()))), emptyList()),
            SearchDetails.NotConfigured,
        )

    @Test
    fun `the list starts loading, under the title it was opened for`() = runTest {
        viewModel().state.test {
            val first = awaitItem()
            assertEquals("Severance", first.title)
            assertEquals(StreamsContent.Loading, first.content)
        }
    }

    @Test
    fun `releases show as soon as the add-on answers`() = runTest {
        repository.respond("tt5:2:3", answer(stream("4K"), stream("1080p")))

        viewModel().state.test {
            val content = expectMostRecentItem().content as StreamsContent.Loaded
            assertEquals(listOf("4K", "1080p"), content.sections.single().rows.map { it.title })
        }
    }

    @Test
    fun `the episode and the backdrop arrive with the title's detail`() = runTest {
        val episode = Video("tt5:2:3", "Who Is Alive?", 2, 3, released = null, thumbnail = null, overview = null)
        meta.respond(
            ContentType.Series,
            "tt5",
            Outcome.Success(
                metaDetail("tt5", "Severance", ContentType.Series)
                    .copy(background = "https://img.example.net/tt5-bg.jpg", videos = listOf(episode))
            ),
        )

        viewModel().state.test {
            val state = expectMostRecentItem()
            assertEquals("S2 · E3 · Who Is Alive?", state.episode)
            assertEquals("https://img.example.net/tt5-bg.jpg", state.backdrop)
        }
    }

    @Test
    fun `choosing a release hands it to the player's holder, with its subtitles and the device's languages`() =
        runTest {
            val own = subtitle("eng")
            val release = stream("4K").copy(subtitles = listOf(own))
            repository.respond("tt5:2:3", answer(stream("720p"), release))
            val model = viewModel()

            model.state.test {
                val row = (expectMostRecentItem().content as StreamsContent.Loaded).sections.single().rows[1]

                assertTrue(model.choose(row.key))
            }

            val chosen = holder.get("tt5:2:3")!!
            assertSame(release, chosen.stream)
            assertEquals("Severance", chosen.title)
            assertEquals(listOf(own), chosen.subtitles)
            assertFalse(chosen.preferredAudioLanguages.isEmpty())
            assertEquals(chosen.preferredAudioLanguages, chosen.preferredSubtitleLanguages)
        }

    @Test
    fun `the languages chosen in Settings go to the player instead of the device's`() = runTest {
        preferences.update {
            it.copy(playback = PlaybackPreferences(audioLanguage = "ja", subtitleLanguage = "en"))
        }
        repository.respond("tt5:2:3", answer(stream("4K")))
        val model = viewModel()

        model.state.test {
            val row = (expectMostRecentItem().content as StreamsContent.Loaded).sections.single().rows.single()
            assertTrue(model.choose(row.key))
        }

        val chosen = holder.get("tt5:2:3")!!
        assertEquals(listOf("jpn", "ja"), chosen.preferredAudioLanguages)
        assertEquals(listOf("eng", "en"), chosen.preferredSubtitleLanguages)
    }

    @Test
    fun `subtitles switched off in Settings prefer no subtitle language`() = runTest {
        preferences.update { it.copy(playback = PlaybackPreferences(subtitles = SubtitleMode.Off)) }
        repository.respond("tt5:2:3", answer(stream("4K")))
        val model = viewModel()

        model.state.test {
            val row = (expectMostRecentItem().content as StreamsContent.Loaded).sections.single().rows.single()
            assertTrue(model.choose(row.key))
        }

        assertEquals(emptyList<String>(), holder.get("tt5:2:3")!!.preferredSubtitleLanguages)
    }

    @Test
    fun `a row that is not in the list chooses nothing`() = runTest {
        repository.respond("tt5:2:3", answer(stream("4K")))
        val model = viewModel()

        model.state.test {
            expectMostRecentItem()
            assertFalse(model.choose("nowhere/9"))
        }
        assertNull(holder.get("tt5:2:3"))
    }

    @Test
    fun `trying again asks the add-ons again and shows loading meanwhile`() = runTest {
        val model = viewModel()
        model.state.test {
            expectMostRecentItem()
            assertEquals(1, repository.requests.size)

            repository.respond("tt5:2:3", answer(stream("4K")))
            model.retry()

            assertEquals(2, repository.requests.size)
            assertTrue(expectMostRecentItem().content is StreamsContent.Loaded)
        }
    }
}
