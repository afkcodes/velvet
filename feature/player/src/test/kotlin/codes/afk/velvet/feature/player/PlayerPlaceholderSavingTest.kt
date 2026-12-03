package codes.afk.velvet.feature.player

import codes.afk.velvet.core.model.isWatched
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.testing.report
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A placeholder clip changes nothing of what is kept: the saved place, what is watched, the release remembered. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceTimeBy
internal class PlayerPlaceholderSavingTest : PlaceholderTestBase() {
    @Test
    fun `a clip that plays to its end is not the film watched`() = runPlayerTest {
        film(first)
        player()

        clipPlays()
        advanceTimeBy(SAVE_EVERY_MILLIS + 1)
        clipPlays(PlaybackStatus.Ended, atMs = 30_000)

        assertNull(saved())
    }

    @Test
    fun `a clip leaves the saved place where it was`() = runPlayerTest {
        savedAt(1.hours)
        film(first)
        player(request.copy(resume = true))

        clipPlays()
        advanceTimeBy(SAVE_EVERY_MILLIS + 1)
        clipPlays(PlaybackStatus.Ended, atMs = 30_000)

        assertEquals(1.hours, saved()?.position)
        assertEquals(false, saved()?.isWatched)
    }

    @Test
    fun `a clip is never kept as the release Resume plays again`() = runPlayerTest {
        film(first)
        player()

        clipPlays()
        advanceTimeBy(SAVE_EVERY_MILLIS + 1)

        assertNull(remembered())
    }

    @Test
    fun `leaving or stopping on a clip saves nothing`() = runPlayerTest {
        film(first)
        val model = player()

        clipPlays(atMs = 8_000)
        model.onStopped()
        model.onLeave {}

        assertNull(saved())
        assertNull(remembered())
    }

    @Test
    fun `a clip's end is not an episode's credits, so the next episode neither shows nor plays`() = runPlayerTest {
        series("A")
        val model = player(seriesRequest())

        clipPlays(atMs = 25_000)
        advanceTimeBy(2_000)
        assertNull(model.state.value.upNext)
        clipPlays(PlaybackStatus.Ended, atMs = 30_000)
        advanceTimeBy(30_000)

        assertTrue(opened.none { it.startsWith("tt5:1:2") })
        assertNull(progress.progress("tt5:1:1").first())
    }

    @Test
    fun `a Resume an hour into a clip that ends at once saves nothing over the saved place`() = runPlayerTest {
        savedAt(1.hours)
        film(first)
        player(request.copy(resume = true))

        clipPlays(PlaybackStatus.Ended, atMs = 30_000)
        advanceTimeBy(1.minutes.inWholeMilliseconds)

        assertEquals(1.hours, saved()?.position)
    }

    @Test
    fun `the film the player goes on to is saved and remembered as any`() = runPlayerTest {
        savedAt(1.hours)
        film(first, second)
        player(request.copy(resume = true))

        clipPlays(PlaybackStatus.Ended, atMs = 30_000)
        filmPlays(at = 1.hours)
        controller.report(PlaybackProgress(70.minutes.inWholeMilliseconds, 0, null))
        advanceTimeBy(SAVE_EVERY_MILLIS + 1)

        assertEquals(70.minutes, saved()?.position)
        assertEquals("Dune.2021.1080p.B", remembered()?.name)
    }
}
