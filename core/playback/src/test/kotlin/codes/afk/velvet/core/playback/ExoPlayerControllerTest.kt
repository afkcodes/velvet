package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.test.utils.FakeDataSet
import androidx.media3.test.utils.FakeDataSource
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
import codes.afk.velvet.core.model.Subtitle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExoPlayerControllerTest {
    private val request =
        PlaybackRequest(url = "https://cdn.example/secret-token/movie.mkv", title = "Dune", startPositionMs = 0)

    private fun TestScope.harness(
        behavior: SourceBehavior = SourceBehavior.Plays,
        durationMs: Long = 100_000,
    ) = ControllerHarness(backgroundScope, behavior = behavior, durationMs = durationMs)

    // The player's events reach the controller on the main looper, after the state they describe has changed.
    private fun ControllerHarness.settle() {
        TestPlayerRunHelper.runUntilPendingCommandsAreFullyHandled(player)
        ShadowLooper.idleMainLooper()
    }

    private fun ControllerHarness.untilState(state: Int) {
        TestPlayerRunHelper.runUntilPlaybackState(player, state)
        settle()
    }

    private fun ControllerHarness.untilReady() = untilState(Player.STATE_READY)

    private val ControllerHarness.status
        get() = controller.state.value.status

    @Test
    fun `a new controller is idle`() = runTest {
        val h = harness()
        assertEquals(PlayerState(), h.controller.state.value)
        assertEquals(0L, h.controller.currentPositionMs())
    }

    @Test
    fun `preparing buffers, then is ready without playing`() = runTest {
        val h = harness()
        h.controller.prepare(request)
        assertTrue(h.status is PlaybackStatus.Buffering)
        h.untilReady()
        assertEquals(PlaybackStatus.Ready, h.status)
        assertEquals(100_000L, h.controller.state.value.durationMs)
    }

    @Test
    fun `playback starts at the request's start position`() = runTest {
        val h = harness()
        h.controller.prepare(request.copy(startPositionMs = 30_000))
        h.untilReady()
        assertEquals(30_000L, h.controller.currentPositionMs())
    }

    @Test
    fun `play and pause move between playing and paused`() = runTest {
        val h = harness()
        h.controller.prepare(request)
        h.untilReady()
        h.controller.play()
        h.settle()
        assertEquals(PlaybackStatus.Playing, h.status)
        h.controller.pause()
        h.settle()
        assertEquals(PlaybackStatus.Paused, h.status)
    }

    @Test
    fun `playing to the end is ended`() = runTest {
        val h = harness(durationMs = 5_000)
        h.controller.prepare(request)
        h.controller.play()
        h.untilState(Player.STATE_ENDED)
        assertEquals(PlaybackStatus.Ended, h.status)
    }

    @Test
    fun `seekTo and seekBy stay inside the media`() = runTest {
        val h = harness()
        h.controller.prepare(request.copy(startPositionMs = 50_000))
        h.untilReady()
        h.controller.seekBy(-10_000)
        h.settle()
        assertEquals(40_000L, h.controller.currentPositionMs())
        h.controller.seekBy(-1_000_000)
        h.settle()
        assertEquals(0L, h.controller.currentPositionMs())
        h.controller.seekBy(1_000_000)
        h.settle()
        assertEquals(100_000.0, h.controller.currentPositionMs().toDouble(), 1.0)
        h.controller.seekTo(-5)
        h.settle()
        assertEquals(0L, h.controller.currentPositionMs())
        h.controller.seekTo(12_345)
        h.settle()
        assertEquals(12_345L, h.controller.currentPositionMs())
    }

    @Test
    fun `while the source has not answered the state is buffering at zero, and stays so`() = runTest {
        val h = harness(behavior = SourceBehavior.Stalls)
        h.controller.prepare(request)
        assertEquals(PlaybackStatus.Buffering(0), h.status)
        testScheduler.advanceTimeBy(2_000)
        testScheduler.runCurrent()
        assertEquals(PlaybackStatus.Buffering(0), h.status)
    }

    @Test
    fun `a refused link is an error that says to choose another release`() = runTest {
        val h = harness(behavior = SourceBehavior.Fails(403))
        h.controller.prepare(request)
        TestPlayerRunHelper.runUntilError(h.player)
        h.settle()
        assertEquals(PlaybackStatus.Error(PlaybackError.SourceUnavailable(403)), h.status)
        assertEquals(Recovery.CHOOSE_ANOTHER_RELEASE, PlaybackError.SourceUnavailable(403).recovery)
    }

    @Test
    fun `a failure never puts the link in the log`() = runTest {
        val h = harness(behavior = SourceBehavior.Fails(403))
        h.controller.prepare(request.copy(requestHeaders = mapOf("Authorization" to "Bearer hunter2")))
        TestPlayerRunHelper.runUntilError(h.player)
        h.settle()
        assertTrue(h.logger.lines.isNotEmpty())
        h.logger.lines.forEach {
            assertFalse(it, it.contains("secret-token") || it.contains("cdn.example") || it.contains("hunter2"))
        }
    }

    @Test
    fun `retry after an error plays on from the same position`() = runTest {
        val h = harness(behavior = SourceBehavior.Fails(503))
        h.controller.prepare(request.copy(startPositionMs = 20_000))
        TestPlayerRunHelper.runUntilError(h.player)
        h.settle()
        assertEquals(Recovery.RETRY, (h.status as PlaybackStatus.Error).error.recovery)
        h.source.behavior = SourceBehavior.Plays
        h.controller.retry()
        h.untilReady()
        assertEquals(PlaybackStatus.Ready, h.status)
        assertEquals(20_000L, h.controller.currentPositionMs())
    }

    @Test
    fun `preparing again starts over as ready, not paused`() = runTest {
        val h = harness()
        h.controller.prepare(request)
        h.untilReady()
        h.controller.play()
        h.settle()
        h.controller.pause()
        h.settle()
        h.controller.prepare(request.copy(title = "Dune: Part Two"))
        h.untilReady()
        assertEquals(PlaybackStatus.Ready, h.status)
    }

    @Test
    fun `the request's link, title and subtitles reach the player`() = runTest {
        val h = harness()
        val subtitle = Subtitle("os-1", "https://subs.example/en.srt", "eng")
        h.controller.prepare(request.copy(subtitles = listOf(subtitle)))
        val item = h.source.items.single()
        assertEquals("Dune", item.mediaMetadata.title)
        assertEquals(1, item.localConfiguration!!.subtitleConfigurations.size)
        assertEquals("os-1", item.localConfiguration!!.subtitleConfigurations.single().id)
    }

    @Test
    fun `the request's headers go to the stream's host and nowhere else`() = runTest {
        val h = harness()
        h.controller.prepare(request.copy(requestHeaders = mapOf("Authorization" to "Bearer token")))
        val upstream = FakeDataSource(FakeDataSet().apply { newDefaultData().appendReadData(ByteArray(4)) })
        val opened = h.headers.wrap { upstream as DataSource }.createDataSource()
        opened.open(DataSpec(Uri.parse("https://cdn.example/secret-token/movie.mkv")))
        opened.close()
        opened.open(DataSpec(Uri.parse("https://subs.example/en.srt")))
        val specs = upstream.getAndClearOpenedDataSpecs()
        assertEquals(mapOf("Authorization" to "Bearer token"), specs[0].httpRequestHeaders)
        assertEquals(emptyMap<String, String>(), specs[1].httpRequestHeaders)
    }

    @Test
    fun `a media session is bound to the player for media keys`() = runTest {
        val h = harness()
        assertSame(h.player, h.controller.session.player)
    }

    @Test
    fun `releasing frees the player, goes idle and remembers the last position`() = runTest {
        val h = harness()
        h.controller.prepare(request.copy(startPositionMs = 7_000))
        h.untilReady()
        h.controller.release()
        assertTrue(h.player.isReleased)
        assertEquals(PlayerState(), h.controller.state.value)
        assertEquals(7_000L, h.controller.currentPositionMs())
        h.controller.release()
    }

    @Test
    fun `no progress or diagnostics are produced after release`() = runTest {
        val h = harness()
        h.controller.prepare(request)
        h.untilReady()
        h.controller.release()
        val progress = h.controller.progress.value
        testScheduler.advanceTimeBy(5_000)
        assertEquals(progress, h.controller.progress.value)
        assertNull(h.controller.diagnostics.value.video)
    }
}
