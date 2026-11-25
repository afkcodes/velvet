package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The start and the stalls, timed on the player's clock. */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
class TimingTraceTest {
    private val trace = TimingTrace()
    private val position = Player.PositionInfo(null, 0, null, null, 0, 0, 0, 0, 0)

    private fun at(ms: Long) = EventTime(ms, Timeline.EMPTY, 0, null, 0, Timeline.EMPTY, 0, null, 0, 0)

    private fun state(ms: Long, state: Int) = trace.onPlaybackStateChanged(at(ms), state)

    private fun firstFrame(ms: Long) = trace.onRenderedFirstFrame(at(ms), Any(), ms)

    private fun seek(ms: Long) =
        trace.onPositionDiscontinuity(at(ms), position, position, Player.DISCONTINUITY_REASON_SEEK)

    /** Prepared at 1 s, playing wanted, the first frame at 2.8 s. */
    private fun started() {
        trace.reset(atMs = 1_000)
        trace.onPlayWhenReadyChanged(at(1_000), true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        state(1_000, Player.STATE_BUFFERING)
        state(2_700, Player.STATE_READY)
        firstFrame(2_800)
    }

    @Test
    fun `the start is the time from prepare to the first frame, counted once`() {
        assertNull(trace.startupMs)
        started()
        firstFrame(9_000)

        assertEquals(1_800L, trace.startupMs)
        assertEquals(0, trace.stalls)
    }

    @Test
    fun `waiting for data while playing after the first frame is a stall, and its time adds up`() {
        started()
        state(10_000, Player.STATE_BUFFERING)
        state(11_500, Player.STATE_READY)
        state(20_000, Player.STATE_BUFFERING)

        assertEquals(2, trace.stalls)
        assertEquals(1_500L + 400L, trace.stalledMs(nowMs = 20_400))
        state(21_000, Player.STATE_READY)
        assertEquals(2_500L, trace.stalledMs(nowMs = 30_000))
    }

    @Test
    fun `a seek waits for data without stalling`() {
        started()
        seek(10_000)
        state(10_000, Player.STATE_BUFFERING)
        state(10_600, Player.STATE_READY)
        state(15_000, Player.STATE_BUFFERING)

        assertEquals(1, trace.stalls)
    }

    @Test
    fun `waiting while paused is not a stall, and pausing ends one`() {
        started()
        state(10_000, Player.STATE_BUFFERING)
        trace.onPlayWhenReadyChanged(at(10_300), false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        state(12_000, Player.STATE_READY)
        state(13_000, Player.STATE_BUFFERING)

        assertEquals(1, trace.stalls)
        assertEquals(300L, trace.stalledMs(nowMs = 14_000))
    }

    @Test
    fun `before the first frame nothing is a stall, and new media starts over`() {
        trace.reset(atMs = 0)
        trace.onPlayWhenReadyChanged(at(0), true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        state(0, Player.STATE_BUFFERING)
        assertEquals(0, trace.stalls)

        started()
        state(5_000, Player.STATE_BUFFERING)
        trace.reset(atMs = 6_000)

        assertEquals(0, trace.stalls)
        assertEquals(0L, trace.stalledMs(nowMs = 7_000))
        assertNull(trace.startupMs)
    }
}
