package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.robolectric.TestPlayerRunHelper
import codes.afk.velvet.core.model.PlaybackRequest
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper

/**
 * A start that hears nothing from its link within [ExoPlayerController.NO_ANSWER_MS] is a refused link, which the
 * player's recovery mends, rather than minutes of Media3's connect and read timeouts and retries.
 */
@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ControllerAnswerTest {
    private val link = "https://resolver.example/resolve/secret-config/film.mkv"
    private val request = PlaybackRequest(url = link, title = "Film")
    private val redirects = RedirectMemory().apply { remember(Uri.parse(link), Uri.parse("https://cdn.example/f")) }

    private fun TestScope.harness(behavior: SourceBehavior) =
        ControllerHarness(
            backgroundScope,
            behavior = behavior,
            answers = AnswerSetup(ExoPlayerController.NO_ANSWER_MS, redirects),
        )

    private fun TestScope.after(ms: Long) {
        testScheduler.advanceTimeBy(ms)
        testScheduler.runCurrent()
        ShadowLooper.idleMainLooper()
    }

    @Test
    fun `a link that sends nothing for 8 s is taken as refused, and where it led is forgotten`() = runTest {
        val h = harness(SourceBehavior.Stalls)
        h.controller.prepare(request)
        h.controller.play()
        ShadowLooper.idleMainLooper()

        after(ExoPlayerController.NO_ANSWER_MS - 1)
        assertTrue(h.controller.state.value.status is PlaybackStatus.Buffering)

        after(1)
        assertEquals(PlaybackStatus.Error(PlaybackError.SourceUnavailable(null)), h.controller.state.value.status)
        assertNull(redirects.targetOf(Uri.parse(link)))
        assertTrue(h.logger.lines.none { it.contains("secret-config") })
    }

    @Test
    fun `a link whose first byte came is never taken as refused, however slow the rest`() = runTest {
        val h = harness(SourceBehavior.Stalls)
        h.controller.prepare(request)
        h.parts.start.read(Uri.parse(link))

        after(60_000)

        assertTrue(h.controller.state.value.status is PlaybackStatus.Buffering)
    }

    @Test
    fun `a start that plays is never taken as refused`() = runTest {
        val h = harness(SourceBehavior.Plays)
        h.controller.prepare(request)
        TestPlayerRunHelper.runUntilPlaybackState(h.player, Player.STATE_READY)
        ShadowLooper.idleMainLooper()

        after(60_000)

        assertTrue(h.controller.state.value.status !is PlaybackStatus.Error)
    }

    @Test
    fun `preparing again gives the link its 8 s again`() = runTest {
        val h = harness(SourceBehavior.Stalls)
        h.controller.prepare(request)
        after(ExoPlayerController.NO_ANSWER_MS / 2)
        h.controller.prepare(request)

        after(ExoPlayerController.NO_ANSWER_MS - 1)

        assertTrue(h.controller.state.value.status is PlaybackStatus.Buffering)
    }
}
