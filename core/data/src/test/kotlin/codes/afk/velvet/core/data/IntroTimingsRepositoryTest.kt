package codes.afk.velvet.core.data

import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.datastore.CachedIntroTimings
import codes.afk.velvet.core.model.AppPreferences
import codes.afk.velvet.core.model.IntroTimings
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.SkipSpan
import codes.afk.velvet.core.network.EpisodeSegments
import codes.afk.velvet.core.network.IntroTimingsSource
import codes.afk.velvet.core.network.TimedSegment
import codes.afk.velvet.core.testing.FakeIntroTimingsStore
import codes.afk.velvet.core.testing.FakeLogger
import codes.afk.velvet.core.testing.FakePreferencesStore
import codes.afk.velvet.core.testing.FixedClock
import java.io.IOException
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeSource(var answer: suspend () -> Outcome<EpisodeSegments>) : IntroTimingsSource {
    val asked = mutableListOf<Triple<String, Int, Int>>()

    override suspend fun episode(imdbId: String, season: Int, episode: Int): Outcome<EpisodeSegments> {
        asked += Triple(imdbId, season, episode)
        return answer()
    }
}

@OptIn(ExperimentalCoroutinesApi::class) // currentTime: virtual time
class IntroTimingsRepositoryTest {
    private val clock = FixedClock()
    private val store = FakeIntroTimingsStore()
    private val preferences = FakePreferencesStore()
    private val found =
        EpisodeSegments(
            intro = listOf(TimedSegment(125_200, 203_992), TimedSegment(206_113, 284_905)),
            recap = listOf(TimedSegment(1_000, null)),
        )
    private val source = FakeSource { Outcome.Success(found) }
    private val timings = IntroTimings(SkipSpan(125_200, 203_992), SkipSpan(1_000, null))

    private val repository = DefaultIntroTimingsRepository(source, store, preferences, clock, FakeLogger())

    private val episode = "tt11280740:1:3"

    @Test
    fun `an episode gets the best-supported intro and recap, asked by its imdb id, season and number`() = runTest {
        assertEquals(timings, repository.timings(episode))
        assertEquals(listOf(Triple("tt11280740", 1, 3)), source.asked)
    }

    @Test
    fun `a movie, another id scheme or a malformed id is never asked about`() = runTest {
        listOf("tt0133093", "kitsu:1:2:3", "tt11280740:x:3", "tt11280740:1", "").forEach {
            assertEquals(it, IntroTimings.None, repository.timings(it))
        }
        assertTrue(source.asked.isEmpty())
    }

    @Test
    fun `with the setting off nothing is asked, even of what is kept`() = runTest {
        repository.timings(episode)
        preferences.update { AppPreferences(playback = PlaybackPreferences(findIntroTimings = false)) }

        assertEquals(IntroTimings.None, repository.timings(episode))
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `a second play within a week asks nobody`() = runTest {
        repository.timings(episode)
        clock.advanceBy(6.days)

        assertEquals(timings, repository.timings(episode))
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `timings kept for over a week are asked for again`() = runTest {
        repository.timings(episode)
        clock.advanceBy(8.days)

        repository.timings(episode)

        assertEquals(2, source.asked.size)
    }

    @Test
    fun `no timings is kept too, for a day`() = runTest {
        source.answer = { Outcome.Success(EpisodeSegments(emptyList(), emptyList())) }

        assertEquals(IntroTimings.None, repository.timings(episode))
        clock.advanceBy(12.hours)
        repository.timings(episode)
        assertEquals(1, source.asked.size)

        clock.advanceBy(13.hours)
        repository.timings(episode)
        assertEquals(2, source.asked.size)
    }

    @Test
    fun `a series the database does not know is no timings, kept the same`() = runTest {
        source.answer = { Outcome.Failure(DomainError.NotFound) }

        assertEquals(IntroTimings.None, repository.timings(episode))
        assertEquals(IntroTimings.None, repository.timings(episode))
        assertEquals(1, source.asked.size)
    }

    @Test
    fun `a failure is no timings and is not kept, so the next play asks again`() = runTest {
        source.answer = { Outcome.Failure(DomainError.Network) }

        assertEquals(IntroTimings.None, repository.timings(episode))
        assertEquals(IntroTimings.None, repository.timings(episode))
        assertEquals(2, source.asked.size)
        assertTrue(store.entries.first().isEmpty())
    }

    @Test
    fun `when the database cannot be reached an old answer is better than none`() = runTest {
        repository.timings(episode)
        clock.advanceBy(10.days)
        source.answer = { Outcome.Failure(DomainError.Timeout) }

        assertEquals(timings, repository.timings(episode))
    }

    @Test
    fun `a database that does not answer in three seconds is given up on, without blocking more than that`() = runTest {
        source.answer = { awaitCancellation() }

        assertEquals(IntroTimings.None, repository.timings(episode))
        assertEquals(3_000, currentTime)
    }

    @Test
    fun `a store that cannot be written still gives the timings`() = runTest {
        store.failWith = IOException("disk full")

        assertEquals(timings, repository.timings(episode))
    }

    @Test
    fun `only the newest few hundred episodes are kept`() = runTest {
        repeat(INTRO_TIMINGS_STORE_SIZE + 5) { repository.timings("tt1:1:${it + 1}") }

        val kept = store.entries.first()

        assertEquals(INTRO_TIMINGS_STORE_SIZE, kept.size)
        assertTrue("tt1:1:${INTRO_TIMINGS_STORE_SIZE + 5}" in kept)
        assertTrue("tt1:1:1" !in kept)
    }

    @Test
    fun `what is kept is by the id, season and number, never a link`() = runTest {
        repository.timings(episode)

        assertEquals(listOf("tt11280740:1:3"), store.entries.first().keys.toList())
        assertEquals(CachedIntroTimings(timings, clock.instant()), store.entries.first().values.single())
    }
}
