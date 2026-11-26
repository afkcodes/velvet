package codes.afk.velvet.core.playback

import codes.afk.velvet.core.common.redactedHost
import codes.afk.velvet.core.model.HostConnections
import codes.afk.velvet.core.model.ParallelDownloading
import java.time.Clock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * What parallel downloading keeps outside the player, which `:app` binds: the viewer's choice (Settings › Playback ›
 * Parallel downloading), and how many connections each host served best when it was last measured, kept between runs.
 * Hosts only, never links. Nothing here throws.
 */
public interface ParallelDownloadsMemory {
    public fun choice(): Flow<ParallelDownloading>

    /** What was last learned of [host]; null when it never was. */
    public suspend fun remembered(host: String): HostConnections?

    /** Keeps [learned] as what [host] serves best. */
    public suspend fun remember(host: String, learned: HostConnections)
}

/**
 * How many connections at once each read-ahead runs, by the host its link names (before any redirect): one while the
 * viewer has parallel downloading off, or for a host that refused more this run ([limit]); what the host served best
 * when it was measured within the last week ([FRESH_FOR], remembered for the process and in [memory]); else none known,
 * and the read-ahead probes ([ConnectionProbe]) and tells what it [learned]. Hosts are kept as [redactedHost] gives
 * them: a Tailscale host, which a plain store never holds, is `tailnet`, and every one shares that entry (the owner's
 * home server is one path whatever its name).
 */
@Singleton
internal class ParallelDownloads
@Inject
constructor(private val memory: ParallelDownloadsMemory, private val clock: Clock) {
    private val known = ConcurrentHashMap<String, HostConnections>()
    private val limited: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** The connections a read-ahead from [host] runs; null when they are to be probed. */
    suspend fun connectionsFor(host: String?): Int? {
        val kept = host?.let(::redactedHost)
        if (kept == null || kept in limited || memory.choice().first() == ParallelDownloading.Off) return 1
        val learned = known[kept] ?: memory.remembered(kept)?.also { known[kept] = it }
        return learned?.takeIf { it.isFresh() }?.connections?.coerceIn(1, ReadAhead.MAX_CONNECTIONS)
    }

    /** [host] serves best with [connections], as a probe just measured. */
    suspend fun learned(host: String, connections: Int) {
        val kept = redactedHost(host)
        val learned = HostConnections(connections, clock.instant())
        known[kept] = learned
        memory.remember(kept, learned)
    }

    /** [host] refused more connections: one, for the rest of this run. What was learned of it is kept. */
    fun limit(host: String) {
        limited += redactedHost(host)
    }

    private fun HostConnections.isFresh(): Boolean {
        val age = Duration.between(measuredAt, clock.instant())
        return !age.isNegative && age < FRESH_FOR
    }

    private companion object {
        /** How long a host's best is trusted before it is measured again: servers and their limits change. */
        val FRESH_FOR: Duration = Duration.ofDays(7)
    }
}

/**
 * The connections one read-ahead runs ([wanted]): a number fixed from the start, or a [probe]'s trials and then its
 * choice, which it tells once ([learned]). Told of the bytes that arrive (on the download threads) and of the pieces in
 * flight (on the read-ahead's), at [elapsedMs] (a monotonic clock); thread-safe.
 */
internal class Connections
private constructor(first: Int, private var probe: ConnectionProbe?, private val elapsedMs: () -> Long) {
    private val target = MutableStateFlow(first)
    private val chosen = MutableStateFlow<Int?>(null)
    private var bytes = 0L
    private var busy = 0

    val wanted: StateFlow<Int> = target.asStateFlow()

    /** Whether it probes, so that what it chooses is to be learned. */
    val probes: Boolean = probe != null

    /** Whether a probe is still measuring the host. */
    val measuring: Boolean
        get() = synchronized(this) { probe != null }

    /** Whether it has settled on several connections: the host is faster over them. */
    val settledOnMany: Boolean
        get() = synchronized(this) { probe == null && target.value > 1 }

    /** What the probe chose, once it has; null until then, and when nothing is probed. */
    val learned: StateFlow<Int?> = chosen.asStateFlow()

    /** [count] more bytes arrived. */
    fun received(count: Long) =
        synchronized(this) {
            bytes += count
            measure()
        }

    /** [count] pieces are in flight now. */
    fun inFlight(count: Int) =
        synchronized(this) {
            busy = count
            measure()
        }

    /** The server refused more connections: one from now on, and nothing is learned. */
    fun limit() =
        synchronized(this) {
            probe = null
            target.value = 1
        }

    private fun measure() {
        val trying = probe ?: return
        trying.update(elapsedMs(), bytes, busy)
        target.value = trying.connections
        trying.chosen?.let {
            chosen.value = it
            probe = null
        }
    }

    companion object {
        fun fixed(connections: Int) = Connections(connections, probe = null) { 0L }

        fun probing(probe: ConnectionProbe, elapsedMs: () -> Long) = Connections(probe.connections, probe, elapsedMs)
    }
}
