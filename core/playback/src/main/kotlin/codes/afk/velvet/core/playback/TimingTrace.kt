package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime

/**
 * How long the first frame took from prepare, and how often and how long playback stalled after it. A stall is the
 * player waiting for data while it is meant to play, after the first frame, not because of a seek. Times are the
 * player's clock (`EventTime.realtimeMs`), as is the `nowMs` the stalled time is read at. Events arrive on the main
 * thread.
 */
@OptIn(UnstableApi::class)
internal class TimingTrace : AnalyticsListener {
    private var preparedAtMs: Long? = null

    /** From prepare to the first frame; null until it is shown. */
    var startupMs: Long? = null
        private set

    var stalls = 0
        private set

    private var stalledMs = 0L
    private var stallStartMs: Long? = null
    private var playWhenReady = false
    private var seeking = false

    /** New media was prepared at [atMs]: everything starts over. */
    fun reset(atMs: Long? = null) {
        preparedAtMs = atMs
        startupMs = null
        stalls = 0
        stalledMs = 0
        stallStartMs = null
        seeking = false
    }

    /** All the time spent stalled, the stall going on now included. */
    fun stalledMs(nowMs: Long): Long = stalledMs + (stallStartMs?.let { nowMs - it } ?: 0)

    override fun onRenderedFirstFrame(eventTime: EventTime, output: Any, renderTimeMs: Long) {
        val prepared = preparedAtMs ?: return
        if (startupMs == null) startupMs = eventTime.realtimeMs - prepared
    }

    override fun onPlayWhenReadyChanged(eventTime: EventTime, playWhenReady: Boolean, reason: Int) {
        this.playWhenReady = playWhenReady
        if (!playWhenReady) endStall(eventTime.realtimeMs)
    }

    override fun onPositionDiscontinuity(
        eventTime: EventTime,
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT) {
            seeking = true
        }
    }

    override fun onPlaybackStateChanged(eventTime: EventTime, state: Int) {
        if (state != Player.STATE_BUFFERING) {
            endStall(eventTime.realtimeMs)
            seeking = false
        } else if (wouldStall && stallStartMs == null) {
            stalls++
            stallStartMs = eventTime.realtimeMs
        }
    }

    // Waiting for data now would be a stall: the first frame has been shown, playing is wanted, and no seek asked it.
    private val wouldStall: Boolean
        get() = startupMs != null && playWhenReady && !seeking

    private fun endStall(atMs: Long) {
        val start = stallStartMs ?: return
        stalledMs += atMs - start
        stallStartMs = null
    }
}
