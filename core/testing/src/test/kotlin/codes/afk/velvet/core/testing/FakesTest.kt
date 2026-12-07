package codes.afk.velvet.core.testing

import app.cash.turbine.test
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CatalogSource
import codes.afk.velvet.core.data.HomeRows
import codes.afk.velvet.core.data.SearchDetails
import codes.afk.velvet.core.data.StreamResults
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.QualitySummary
import codes.afk.velvet.core.model.Resolution
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The fakes carry real behaviour that ViewModel tests rely on, so it is pinned here. */
class FakesTest {
    @Test
    fun `the clock stands still until it is advanced`() {
        val clock = FixedClock()

        assertEquals(clock.instant(), clock.instant())
        clock.advanceBy(5.minutes)
        assertEquals(FixedClock.DEFAULT_START.plusSeconds(300), clock.instant())
    }

    @Test
    fun `the logger keeps every line`() {
        val logger = FakeLogger()

        logger.debug("T", "one")
        logger.warn("T", "two")

        assertEquals(listOf("D/T: one", "W/T: two"), logger.lines)
    }

    @Test
    fun `the add-on repository reorders and marks like the real one`() = runTest {
        val a = addon("a")
        val b = addon("b")
        val c = addon("c")
        val repository = FakeAddonRepository(listOf(a, b, c))

        repository.reorder(c.url, 0)
        assertEquals(listOf("c", "a", "b"), repository.addons.first().map { it.manifest.name.lowercase() })

        repository.markAiostreams(b.url)
        assertEquals(
            listOf("b"),
            repository.addons.first().filter { it.isAiostreams }.map { it.manifest.name.lowercase() },
        )

        repository.remove(a.url)
        assertEquals(2, repository.addons.first().size)
    }

    @Test
    fun `the add-on repository installs what add is told to answer`() = runTest {
        val repository = FakeAddonRepository()
        assertEquals(Outcome.Failure(DomainError.NotAnAddon), repository.add("https://x.example.net/manifest.json"))

        repository.addOutcome = Outcome.Success(addon("a"))
        repository.add("https://x.example.net/manifest.json")

        assertEquals(1, repository.addons.first().size)
    }

    @Test
    fun `the watchlist lists the latest add first and adding again moves it up`() = runTest {
        val clock = FixedClock()
        val watchlist = FakeWatchlistRepository(clock)

        watchlist.add(watchedTitle("tt1"))
        clock.advanceBy(1.minutes)
        watchlist.add(watchedTitle("tt2"))
        clock.advanceBy(1.minutes)
        watchlist.add(watchedTitle("tt1"))

        assertEquals(listOf("tt1", "tt2"), watchlist.items.first().map { it.id })
        watchlist.isOnWatchlist(ContentType.Movie, "tt2").test { assertEquals(true, awaitItem()) }
    }

    @Test
    fun `adding fails when told to`() = runTest {
        val watchlist = FakeWatchlistRepository().apply { failWith = DomainError.Storage }

        assertEquals(Outcome.Failure(DomainError.Storage), watchlist.add(watchedTitle()))
        assertEquals(emptyList<Any>(), watchlist.items.first())
    }

    @Test
    fun `continue watching follows the real rules`() = runTest {
        val clock = FixedClock()
        val progress = FakeProgressRepository(clock)

        progress.record("tt1:1:1", watchedTitle("tt1", ContentType.Series), 10.minutes, 50.minutes)
        clock.advanceBy(1.minutes)
        progress.record("tt1:1:2", watchedTitle("tt1", ContentType.Series), 5.minutes, 50.minutes)
        clock.advanceBy(1.minutes)
        progress.record("tt2", watchedTitle("tt2"), 99.minutes, 100.minutes)
        clock.advanceBy(1.minutes)
        progress.record("tt3", watchedTitle("tt3"), 1.minutes, 100.minutes)

        assertEquals(listOf("tt3", "tt1:1:2"), progress.continueWatching().first().map { it.videoId })
        assertEquals(listOf("tt3"), progress.continueWatching(limit = 1).first().map { it.videoId })
    }

    @Test
    fun `a title's progress lists its own videos only`() = runTest {
        val progress = FakeProgressRepository()

        progress.record("tt1:1:1", watchedTitle("tt1", ContentType.Series), 10.minutes, 50.minutes)
        progress.record("tt1:1:2", watchedTitle("tt1", ContentType.Series), 5.minutes, 50.minutes)
        progress.record("tt1", watchedTitle("tt1"), 5.minutes, 50.minutes)
        progress.record("tt2:1:1", watchedTitle("tt2", ContentType.Series), 5.minutes, 50.minutes)

        val listed = progress.titleProgress(ContentType.Series, "tt1").first().map { it.videoId }
        assertEquals(listOf("tt1:1:1", "tt1:1:2"), listed.sorted())
    }

    @Test
    fun `the catalog repository answers a genre as told, not found otherwise, and records the requests`() = runTest {
        val repository = FakeCatalogRepository()
        repository.respondGenre(ContentType.Movie, "Drama", Outcome.Success(listOf(metaPreview("tt1"))))

        val answer = (repository.titlesInGenre(ContentType.Movie, "Drama") as Outcome.Success).value
        assertEquals(listOf(metaPreview("tt1")), answer.titles)
        assertEquals("Drama", answer.genre)
        assertEquals(Outcome.Failure(DomainError.NotFound), repository.titlesInGenre(ContentType.Movie, "Crime"))
        assertEquals(
            listOf(ContentType.Movie to "Drama", ContentType.Movie to "Crime"),
            repository.genreRequests,
        )
    }

    @Test
    fun `the stores fail writes when told to`() = runTest {
        val addons = FakeInstalledAddonsStore().apply { failWith = IOException("full") }
        val account = FakeAiostreamsAccountStore().apply { failWith = IOException("full") }

        var thrown = 0
        try {
            addons.update { it }
        } catch (_: IOException) {
            thrown++
        }
        try {
            account.set(null)
        } catch (_: IOException) {
            thrown++
        }

        assertEquals(2, thrown)
    }

    @Test
    fun `the meta repository answers what it was told, and not found otherwise`() = runTest {
        val repository = FakeMetaRepository()
        repository.respond(ContentType.Movie, "tt1", Outcome.Success(metaDetail("tt1")))

        repository.meta(ContentType.Movie, "tt1").test {
            assertTrue(awaitItem() is Outcome.Success)
            awaitComplete()
        }
        assertEquals(Outcome.Failure(DomainError.NotFound), repository.meta(ContentType.Movie, "tt9").first())
    }

    @Test
    fun `the catalog repository shows the rows it holds and records load more requests`() = runTest {
        val repository = FakeCatalogRepository()
        val rows = HomeRows(emptyList(), emptyList(), isRefreshing = true)
        val source = CatalogSource(CatalogKey(AddonKey("k"), ContentType.Movie, "top"), "Addon", "Popular")

        repository.rows.value = rows
        repository.loadMoreOutcome = Outcome.Success(20)

        assertEquals(rows, repository.homeRows(flowOf(emptyList())).first())
        assertEquals(Outcome.Success(20), repository.loadMore(source))
        assertEquals(listOf(source), repository.loadMoreRequests)
    }

    @Test
    fun `the stream repository emits what it was told and records the request`() = runTest {
        val repository = FakeStreamRepository()
        val snapshot = StreamResults(AddonResponses(emptyList(), emptyList()), SearchDetails.NotConfigured)
        repository.respond("tt1", snapshot)

        assertEquals(listOf(snapshot), repository.streams(ContentType.Movie, "tt1").toList())
        assertEquals(emptyList<StreamResults>(), repository.streams(ContentType.Movie, "tt9").toList())
        assertEquals(listOf(ContentType.Movie to "tt1", ContentType.Movie to "tt9"), repository.requests)
    }

    @Test
    fun `the stream repository can answer with a flow of its own`() = runTest {
        val repository = FakeStreamRepository()
        val snapshot = StreamResults(AddonResponses(emptyList(), emptyList()), SearchDetails.NotConfigured)
        repository.respond("tt1", flowOf(snapshot, snapshot))

        assertEquals(listOf(snapshot, snapshot), repository.streams(ContentType.Movie, "tt1").toList())
    }

    @OptIn(ExperimentalCoroutinesApi::class) // runCurrent: lets both requests start before the gate opens
    @Test
    fun `the quality repository answers what it was told, waits while told to, and records cancellations`() = runTest {
        val repository = FakeQualityRepository()
        val summary = QualitySummary(Resolution.Uhd, null, null, captions = true)
        repository.respond("tt1", summary)

        assertEquals(summary, repository.quality(ContentType.Movie, "tt1"))
        assertEquals(null, repository.quality(ContentType.Movie, "tt9"))

        repository.answering.value = false
        val waiting = async { repository.quality(ContentType.Movie, "tt1") }
        val abandoned = async { repository.quality(ContentType.Series, "tt2:1:1") }
        runCurrent()
        abandoned.cancel()
        repository.answering.value = true

        assertEquals(summary, waiting.await())
        assertEquals(listOf("tt2:1:1"), repository.cancelled)
        assertEquals(
            listOf(
                ContentType.Movie to "tt1",
                ContentType.Movie to "tt9",
                ContentType.Movie to "tt1",
                ContentType.Series to "tt2:1:1",
            ),
            repository.requests,
        )
    }

    @Test
    fun `the subtitle repository answers what it was told and records the request`() = runTest {
        val repository = FakeSubtitleRepository()
        repository.outcome = Outcome.Success(mapOf("eng" to listOf(subtitle("eng"))))

        assertEquals(
            listOf("eng"),
            repository.subtitles(ContentType.Movie, "tt1").let { (it as Outcome.Success).value.keys.toList() },
        )
        assertEquals(listOf("tt1"), repository.requests)
    }
}
