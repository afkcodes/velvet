package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.PlaybackStatus

/** Nothing is decided this long after a start or a seek: the buffer is filling, as it should. */
private const val SETTLE_MS = 15_000L

/** At most one step down (or offer of one) in this long. */
private const val COOLDOWN_MS = 120_000L

/** Two stalls within this long step down. */
private const val STALL_WINDOW_MS = 180_000L
private const val STALLS_TO_STEP = 2

/** The download rate is the connection's over this long. */
private const val RATE_WINDOW_MS = 20_000L

/** Downloads behind the release step down once the buffer ahead is under this. */
private const val LOW_BUFFER_MS = 20_000L

/** The fastest the player plays (see [SPEEDS]): a playhead that moves more than this between two looks was moved. */
private const val FASTEST = 2L
private const val SEEK_SLACK_MS = 2_000L

/** Why the player steps down. */
internal enum class StepDownCause {
    /** Downloads fell behind the release's bitrate while the buffer ahead drained under 20 s. */
    Connection,

    /** The film stalled twice within 3 minutes. */
    Stalls,
}

/**
 * What the watch reads of the player each time the engine's diagnostics come (about once a second), at [atMs] on the
 * player screen's clock.
 *
 * @property needBps what the release needs of the connection: its bitrate, else what was measured of its tracks; null
 *   when neither is known, and then the player never steps down.
 * @property file a file played whole: not DASH or HLS, which adapt by themselves, and not live.
 */
internal data class WatchTick(
    val atMs: Long,
    val status: PlaybackStatus,
    val positionMs: Long,
    val network: NetworkDiagnostics,
    val needBps: Long?,
    val file: Boolean,
)

/**
 * Tells, from what the engine reports, when the connection can't keep up with the release playing, before the viewer
 * sees it stall: while the film plays, when the download rate over the last 20 seconds (the speed the connection
 * sustains while the network is busy for the film, [speed]) is below the release's bitrate while the buffer ahead (in
 * memory, and on storage once S2's read-ahead holds some) has drained under 20 seconds, or when it has stalled twice
 * within 3 minutes. Never in the first 15 seconds after a start (the engine's first frame of new media) or a seek (the
 * playhead moved, or the buffer refilled with no stall counted), nor while parallel downloading is still measuring the
 * host and for 15 seconds after (its stalls then not counted), while paused, more than once per 2 minutes ([stepped]),
 * for an adaptive or live stream, or when the release's bitrate is unknown. Pure: told the time with each tick, so it
 * is tested tick by tick.
 */
internal class StallWatch {
    private var last: WatchTick? = null
    private var settledFromMs: Long? = null
    private var refilling = false
    private var steppedAtMs: Long? = null
    private val stallTimes = StallTimes()
    private val speeds = SpeedWindow()

    /** New media was prepared (another release, the same one opened again): it starts over, but keeps the cooldown. */
    fun newMedia() {
        last = null
        settledFromMs = null
        refilling = false
        stallTimes.clear()
    }

    /** A sample of the speed the connection sustains while the player loads, in bits per second, at [atMs]. */
    fun speed(atMs: Long, bitsPerSecond: Long) = speeds.add(atMs, bitsPerSecond)

    /** A step down was made or offered at [atMs]: none other for 2 minutes. */
    fun stepped(atMs: Long) {
        steppedAtMs = atMs
    }

    /** The speed to choose a lighter release for: the last 20 seconds' samples, else the latest one; null: none yet. */
    fun liveSpeedBps(atMs: Long): Long? = speeds.rateAt(atMs) ?: speeds.latestBps

    /** Follows the player to [tick] and says whether to step down now, and why. */
    fun tick(tick: WatchTick): StepDownCause? {
        follow(tick)
        val cause = causeAt(tick)
        last = tick
        return cause
    }

    private fun follow(tick: WatchTick) {
        val before = last
        val network = tick.network
        when {
            network.startupMs == null -> newMedia()
            before == null || settledFromMs == null -> settle(tick.atMs)
            network.stalls < before.network.stalls -> {
                newMedia()
                settle(tick.atMs)
            }
            else -> followPlayhead(before, tick)
        }
        if (network.measuringConnections) {
            // Parallel downloading (S3) is still finding how fast the host is: nothing is settled, and the stalls say
            // nothing of the connection it will have.
            if (settledFromMs != null) settle(tick.atMs)
            stallTimes.clear()
        } else {
            stallTimes.follow(before, tick)
        }
    }

    /** A seek: the playhead moved further than playing moves it, or the buffer refilled with no stall counted. */
    private fun followPlayhead(before: WatchTick, tick: WatchTick) {
        val moved = tick.positionMs - before.positionMs
        val played = (tick.atMs - before.atMs) * FASTEST
        when {
            moved < -SEEK_SLACK_MS || moved > played + SEEK_SLACK_MS -> settle(tick.atMs)
            tick.status is PlaybackStatus.Buffering -> refilling = !stalling(before, tick)
            tick.status == PlaybackStatus.Playing && refilling -> settle(tick.atMs)
        }
    }

    private fun settle(atMs: Long) {
        settledFromMs = atMs
        refilling = false
    }

    private fun causeAt(tick: WatchTick): StepDownCause? {
        val need = tick.needBps
        if (need == null || !mayStep(tick)) return null
        val wantsToPlay = tick.status == PlaybackStatus.Playing || stalling(last, tick)
        return when {
            stallTimes.count >= STALLS_TO_STEP && wantsToPlay -> StepDownCause.Stalls
            starved(tick, need) -> StepDownCause.Connection
            else -> null
        }
    }

    /** A file, past the first 15 seconds since a start or a seek, and not within 2 minutes of the last step. */
    private fun mayStep(tick: WatchTick): Boolean {
        val settled = settledFromMs ?: return false
        val cooling = steppedAtMs?.let { tick.atMs - it < COOLDOWN_MS } ?: false
        return tick.file && !cooling && tick.atMs - settled >= SETTLE_MS
    }

    /**
     * Playing with under 20 seconds ahead (in memory and on storage, [aheadMs]) while the last 20 seconds' downloads
     * came slower than [needBps].
     */
    private fun starved(tick: WatchTick, needBps: Long): Boolean {
        val rate = speeds.rateAt(tick.atMs) ?: return false
        return tick.status == PlaybackStatus.Playing && aheadMs(tick.network) < LOW_BUFFER_MS && rate < needBps
    }
}

/**
 * How long the film plays before it would wait for the network: the player's buffer, and after it what the storage
 * buffer holds (S2; nothing counted while its byte rate is unknown).
 */
private fun aheadMs(network: NetworkDiagnostics): Long = network.bufferedMs + (network.storageAhead?.ms ?: 0)

/** Stalled now: buffering while the engine counts the time as stalled, so the viewer wants it to play. */
private fun stalling(before: WatchTick?, tick: WatchTick): Boolean =
    tick.status is PlaybackStatus.Buffering && before != null && tick.network.stalledMs > before.network.stalledMs

/** When the stalls of the last 3 minutes began, as the engine counts them. */
private class StallTimes {
    private val times = ArrayDeque<Long>()

    val count: Int
        get() = times.size

    fun clear() = times.clear()

    /** Notes the stalls the engine counted between [before] and [tick], and forgets those over 3 minutes old. */
    fun follow(before: WatchTick?, tick: WatchTick) {
        val stalls = tick.network.stalls
        val newStalls = stalls - (before?.network?.stalls ?: stalls)
        repeat(newStalls.coerceAtLeast(0)) { times.addLast(tick.atMs) }
        while (times.isNotEmpty() && times.first() <= tick.atMs - STALL_WINDOW_MS) times.removeFirst()
    }
}

/** The connection's speed samples of the last 20 seconds, and the latest one whatever its age. */
private class SpeedWindow {
    private val samples = ArrayDeque<Pair<Long, Long>>()

    var latestBps: Long? = null
        private set

    fun add(atMs: Long, bitsPerSecond: Long) {
        samples.addLast(atMs to bitsPerSecond)
        latestBps = bitsPerSecond
        while (samples.first().first < atMs - RATE_WINDOW_MS) samples.removeFirst()
    }

    /** The mean of the samples taken in the 20 seconds up to [atMs]; null when there are none. */
    fun rateAt(atMs: Long): Long? {
        val recent = samples.filter { (at, _) -> at >= atMs - RATE_WINDOW_MS }.map { it.second }
        return if (recent.isEmpty()) null else recent.sum() / recent.size
    }
}
