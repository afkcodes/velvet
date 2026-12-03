package codes.afk.velvet.feature.player

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.Resolution
import codes.afk.velvet.core.testing.streamResults
import codes.afk.velvet.core.ui.sources.PLAYING_KEY
import codes.afk.velvet.core.ui.sources.SourceClip
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.core.ui.sources.SourceRowUi
import codes.afk.velvet.core.ui.sources.SourcesContent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.consumeAsFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Sources panel: what it lists, and that it never moves under a finger. */
@OptIn(ExperimentalCoroutinesApi::class) // UnconfinedTestDispatcher
internal class PlayerSourcesTest : PlaceholderTestBase() {
    private fun PlayerViewModel.open() = controls.onOpenPanel(PlayerPanel.Sources)

    private fun PlayerViewModel.close() = controls.onClosePanel()

    private val PlayerViewModel.found: SourcesContent.Found
        get() = state.value.sources?.content as SourcesContent.Found

    /** The releases listed, by the letter that names each. */
    private val List<SourceRowUi>.letters: String
        get() = joinToString("") { it.name.orEmpty().substringAfterLast('.') }

    @Test
    fun `the add-ons are asked when the panel opens, and each time it does`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        assertTrue(streams.requests.isEmpty())

        model.open()
        assertEquals(1, streams.requests.size)
        model.close()
        assertNull(model.state.value.sources)
        model.open()

        assertEquals(2, streams.requests.size)
    }

    @Test
    fun `the release playing stands first and only once, the others as they are ranked`() = runPlayerTest {
        film(first, second, third)
        holder.set(choice(second))
        val model = player()
        filmPlays()

        model.open()

        assertEquals("BAC", model.found.rows.letters)
        assertEquals(listOf(true, false, false), model.found.rows.map { it.isPlaying })
        assertEquals(PLAYING_KEY, model.found.rows.first().key)
        assertEquals(3, model.found.found)
        assertEquals("Dune", model.state.value.sources?.subject)
    }

    @Test
    fun `the release playing is known again by what it is when its link is new`() = runPlayerTest {
        val again = second.copy(source = release("B2").source)
        film(first, again)
        holder.set(choice(second))
        val model = player()
        filmPlays()

        model.open()

        assertEquals("BA", model.found.rows.letters)
    }

    @Test
    fun `it waits with the spinner until the first answer, then lists what came`() = runPlayerTest {
        val answers = Channel<StreamResults>(Channel.UNLIMITED)
        film(first, second)
        streams.respond("tt1", answers.consumeAsFlow())
        val model = player()
        filmPlays()

        model.open()
        assertEquals(SourcesContent.Searching, model.state.value.sources?.content)
        answers.send(streamResults(torrentio, first))
        assertEquals("A", model.found.rows.letters)
        answers.send(streamResults(torrentio, first, second))

        assertEquals("AB", model.found.rows.letters)
    }

    @Test
    fun `from the first touch the list stays as it is until the panel opens again`() = runPlayerTest {
        val answers = Channel<StreamResults>(Channel.UNLIMITED)
        film(first)
        streams.respond("tt1", answers.consumeAsFlow())
        val model = player()
        filmPlays()
        model.open()
        // A touch while there is nothing to touch holds nothing.
        model.transport.onSourcesTouched()
        answers.send(streamResults(torrentio, first))

        model.transport.onSourcesTouched()
        answers.send(streamResults(torrentio, second, first))
        assertEquals("A", model.found.rows.letters)

        streams.respond("tt1", streamResults(torrentio, second, first))
        model.close()
        model.open()
        assertEquals("AB", model.found.rows.letters)
    }

    @Test
    fun `opened again, the list stands while the add-ons are asked, until all have answered`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        model.open()
        model.close()
        val answers = Channel<StreamResults>(Channel.UNLIMITED)
        streams.respond("tt1", answers.consumeAsFlow())

        model.open()
        assertEquals("AB", model.found.rows.letters)
        answers.send(streamResults(torrentio, first, third))
        assertEquals("AB", model.found.rows.letters)
        answers.close()

        assertEquals("AC", model.found.rows.letters)
    }

    @Test
    fun `a list already known stays when nobody answers the second time`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        model.open()
        model.close()
        streams.respond("tt1", nobodyAnswers())

        model.open()

        assertEquals("AB", model.found.rows.letters)
    }

    @Test
    fun `nobody has it, or nobody answers, and Try again asks them again`() = runPlayerTest {
        film(first)
        streams.respond("tt1", streamResults(torrentio))
        val model = player()
        filmPlays()
        model.open()
        assertTrue(model.state.value.sources?.content is SourcesContent.NoneFound)

        streams.respond("tt1", nobodyAnswers())
        model.transport.onAskSourcesAgain()
        assertTrue(model.state.value.sources?.content is SourcesContent.Failed)

        streams.respond("tt1", streamResults(torrentio, first))
        model.transport.onAskSourcesAgain()
        assertEquals("A", model.found.rows.letters)
    }

    private fun nobodyAnswers() =
        StreamResults(
            AddonResponses(listOf(AddonResponse(torrentio, Outcome.Failure(DomainError.Timeout))), emptyList()),
            SearchDetails.NotConfigured,
        )

    @Test
    fun `a resolution shows its releases alone, and the list opens on All again`() = runPlayerTest {
        val uhd = first.copy(name = "[RD+] Torrentio\n4k", description = "Dune.2021.2160p.A\n💾 8 GB")
        film(second, uhd)
        val model = player()
        filmPlays()
        model.open()
        assertEquals(listOf("All", "4K", "1080p"), model.found.filters.map { it.label })

        model.transport.onSourceFilter(SourceFilter.Only(Resolution.Uhd))
        assertEquals("A", model.found.rows.letters)

        model.close()
        model.open()
        assertEquals(2, model.found.rows.size)
    }

    @Test
    fun `one that opened a clip says so, with how long the clip is, in its place in the ranking`() = runPlayerTest {
        film(first, second)
        val model = player()
        opensClip()
        filmPlays()
        assertEquals(listOf("A", "B"), opened)

        model.open()

        assertEquals("BA", model.found.rows.letters)
        assertEquals(listOf(null, SourceClip(episode = false, "0:30")), model.found.rows.map { it.clip })
    }

    @Test
    fun `an episode that isn't the real one says episode`() = runPlayerTest {
        series("A", "B")
        val model = player(seriesRequest())
        opensClip()
        filmPlays()

        model.open()

        assertEquals(listOf(null, SourceClip(episode = true, "0:30")), model.found.rows.map { it.clip })
    }

    @Test
    fun `another episode starting puts the panel away and its list is its own`() = runPlayerTest {
        series("A", "B")
        val model = player(seriesRequest())
        filmPlays()
        model.open()
        assertEquals(2, model.found.rows.size)

        model.moments.onPlayEpisode("tt5:1:2")
        assertEquals(PlayerPanel.None, model.state.value.panel)
        filmPlays()
        streams.respond("tt5:1:2", streamResults(torrentio, third))
        model.open()

        assertEquals("C", model.found.rows.letters)
    }

    @Test
    fun `back from the sources goes to About and from there to More, as they were opened`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()
        listOf(PlayerPanel.Menu, PlayerPanel.About, PlayerPanel.Sources).forEach(model.controls::onOpenPanel)

        val back =
            List(3) {
                model.controls.onPanelBack()
                model.state.value.panel
            }

        assertEquals(listOf(PlayerPanel.About, PlayerPanel.Menu, PlayerPanel.None), back)
    }

    @Test
    fun `no link is in what the panel shows`() = runPlayerTest {
        film(first, second)
        val model = player()
        filmPlays()

        model.open()

        assertTrue("cdn.example" !in model.state.value.toString())
        assertTrue(logger.lines.none { "cdn.example" in it })
    }
}
