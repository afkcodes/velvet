package codes.afk.velvet

import codes.afk.velvet.core.addons.AddonResponse
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.releaseOf
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.ChosenStream
import codes.afk.velvet.core.data.ChosenStreamHolder
import codes.afk.velvet.core.data.Placeholders
import codes.afk.velvet.core.data.ReleasePicker
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.data.VideoInfoLoader
import codes.afk.velvet.core.data.playedReleaseOf
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.Stream
import codes.afk.velvet.core.model.Video
import codes.afk.velvet.core.navigation.Detail
import codes.afk.velvet.core.navigation.Player
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakeMetaRepository
import codes.afk.velvet.core.testing.FakePlaybackCapabilities
import codes.afk.velvet.core.testing.FakePlayerChoicesRepository
import codes.afk.velvet.core.testing.FakePreferencesRepository
import codes.afk.velvet.core.testing.FakeStreamRepository
import codes.afk.velvet.core.testing.FakeWatchlistRepository
import codes.afk.velvet.core.testing.addon
import codes.afk.velvet.core.testing.metaDetail
import codes.afk.velvet.core.testing.startLookups
import codes.afk.velvet.core.testing.stream
import codes.afk.velvet.core.testing.viewingLoader
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Play buttons outside a title's page go straight to the player with the best release. */
class PlayLauncherTest {
    private val meta = FakeMetaRepository()
    private val streams = FakeStreamRepository()
    private val holder = ChosenStreamHolder()
    private val choices = FakePlayerChoicesRepository()
    private val watchlist = FakeWatchlistRepository()
    private val launcher =
        PlayLauncher(
            VideoInfoLoader(meta),
            holder,
            ReleasePicker(
                streams,
                FakePreferencesRepository(),
                holder,
                FakePlaybackCapabilities(),
                viewingLoader(meta = meta),
                Dispatchers.Unconfined,
                startLookups(),
                TimeSource.Monotonic,
                choices,
                FakeLogger(),
                Placeholders(),
            ),
            watchlist,
        )
    private val aio = addon("AIOStreams", isAiostreams = true)
    private val best = stream("[TB+] AIOStreams 4K", url = "https://cdn.example.net/a.mkv")

    private fun offering(videoId: String, vararg found: Stream) =
        streams.respond(
            videoId,
            StreamResults(
                AddonResponses(listOf(AddonResponse(aio, Outcome.Success(found.toList()))), emptyList()),
                SearchDetails.NotConfigured,
            ),
        )

    private fun remember(videoId: String, title: String) =
        holder.set(ChosenStream(videoId, title, stream(), emptyList(), emptyList(), emptyList()))

    @Test
    fun `playing a movie goes straight to the player with its best release`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))
        offering("tt1", best)

        assertEquals(Player("movie", "tt1", "Dune"), launcher.forTitle(ContentType.Movie, "tt1"))
        assertSame(best, holder.get("tt1")?.stream)
    }

    @Test
    fun `playing a series starts its first episode`() = runTest {
        val first = Video("tt5:1:1", "Good News About Hell", 1, 1, null, null, null)
        meta.respond(
            ContentType.Series,
            "tt5",
            Outcome.Success(metaDetail("tt5", "Severance", ContentType.Series).copy(videos = listOf(first))),
        )
        offering("tt5:1:1", best)

        assertEquals(Player("series", "tt5:1:1", "Severance"), launcher.forTitle(ContentType.Series, "tt5"))
    }

    @Test
    fun `a title with nothing to play opens its page, which says so`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))
        offering("tt1")

        assertEquals(Detail("movie", "tt1"), launcher.forTitle(ContentType.Movie, "tt1"))
        assertNull(holder.get("tt1"))
    }

    @Test
    fun `a title nobody knows opens nothing`() = runTest {
        assertNull(launcher.forTitle(ContentType.Movie, "tt404"))
    }

    @Test
    fun `resuming the release that is still remembered goes straight to the player, resuming without asking`() =
        runTest {
            remember("tt1", "Dune")

            assertEquals(
                Player("movie", "tt1", "Dune", resume = true),
                launcher.forVideo(ContentType.Movie, "tt1", resume = true),
            )
        }

    @Test
    fun `resuming a video whose release is not remembered starts its best release, resuming without asking`() =
        runTest {
            meta.respond(ContentType.Series, "tt5", Outcome.Success(metaDetail("tt5", "Severance", ContentType.Series)))
            offering("tt5:2:3", best)
            remember("tt2", "Other")

            assertEquals(
                Player("series", "tt5:2:3", "Severance", resume = true),
                launcher.forVideo(ContentType.Series, "tt5:2:3", resume = true),
            )
            assertSame(best, holder.get("tt5:2:3")?.stream)
        }

    @Test
    fun `playing a video the viewer was in from a poster opens the player to ask`() = runTest {
        remember("tt1", "Dune")

        assertEquals(
            Player("movie", "tt1", "Dune", resume = false),
            launcher.forVideo(ContentType.Movie, "tt1", resume = false),
        )
    }

    private val chosenInSources =
        stream(
            "[TB+] AIOStreams 1080p",
            url = "https://cdn.example.net/b.mkv",
            bingeGroup = "aio|hd",
            filename = "b.mkv",
        )

    @Test
    fun `resuming after a restart plays the release the video last played on, not Play's pick`() = runTest {
        meta.respond(ContentType.Series, "tt5", Outcome.Success(metaDetail("tt5", "Severance", ContentType.Series)))
        offering("tt5:2:3", best, chosenInSources)
        choices.rememberRelease("tt5:2:3", playedReleaseOf(releaseOf(aio, 1, chosenInSources, null)))

        launcher.forVideo(ContentType.Series, "tt5:2:3", resume = true)

        assertSame(chosenInSources, holder.get("tt5:2:3")?.stream)
    }

    @Test
    fun `a poster's start after a restart plays Play's pick, whatever the video played on before`() = runTest {
        meta.respond(ContentType.Series, "tt5", Outcome.Success(metaDetail("tt5", "Severance", ContentType.Series)))
        offering("tt5:2:3", best, chosenInSources)
        choices.rememberRelease("tt5:2:3", playedReleaseOf(releaseOf(aio, 1, chosenInSources, null)))

        launcher.forVideo(ContentType.Series, "tt5:2:3", resume = false)

        assertSame(best, holder.get("tt5:2:3")?.stream)
    }

    @Test
    fun `resuming something with nothing to play opens its title's page`() = runTest {
        assertEquals(Detail("series", "tt404"), launcher.forVideo(ContentType.Series, "tt404:1:2", resume = true))
    }

    @Test
    fun `the watchlist toggle adds a known title with its name and poster, then removes it`() = runTest {
        meta.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1", "Dune")))

        launcher.toggleWatchlist(ContentType.Movie, "tt1")
        val added = watchlist.items.first().single()
        assertEquals("Dune", added.name)
        assertEquals(metaDetail("tt1", "Dune").poster, added.poster)

        launcher.toggleWatchlist(ContentType.Movie, "tt1")
        assertEquals(emptyList<Any>(), watchlist.items.first())
    }

    @Test
    fun `a title nobody knows is not added to the watchlist`() = runTest {
        launcher.toggleWatchlist(ContentType.Movie, "tt404")

        assertEquals(emptyList<Any>(), watchlist.items.first())
    }
}
