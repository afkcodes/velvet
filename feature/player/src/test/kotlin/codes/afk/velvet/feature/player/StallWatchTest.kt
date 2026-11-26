package codes.afk.velvet.feature.player

import codes.afk.velvet.core.playback.NetworkDiagnostics
import codes.afk.velvet.core.playback.PlaybackStatus
import codes.afk.velvet.core.playback.StorageAhead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * When the player steps down: downloads behind the release's bitrate while the buffer drains under 20 s, or two stalls
 * within 3 minutes; never in the first 15 s after a start or a seek, while paused, more than once per 2 minutes, for an
 * adaptive or live stream, or when the release's bitrate is unknown.
 */
class StallWatchTest {
    private val watch = StallWatch()

    /** A 68 Mb/s remux: what the release needs of the connection. */
    private val need = 68_000_000L

    private var nowMs = 0L
    private var positionMs = 600_000L
    private var stalls = 0
    private var stalledMs = 0L

    /** Parallel downloading is still measuring the host (S3). */
    private var measuring = false

    /** One second of the film playing with [bufferedMs] ahead: what the watch decides then. */
    private fun play(
        bufferedMs: Long = 60_000,
        status: PlaybackStatus = PlaybackStatus.Playing,
        needBps: Long? = need,
        file: Boolean = true,
    ): StepDownCause? {
        nowMs += 1_000
        if (status == PlaybackStatus.Playing) positionMs += 1_000
        val network =
            NetworkDiagnostics(
                bufferedMs = bufferedMs,
                stalls = stalls,
                stalledMs = stalledMs,
                startupMs = 900,
                measuringConnections = measuring,
            )
        return watch.tick(WatchTick(nowMs, status, positionMs, network, needBps, file))
    }

    /** [seconds] of playing, as [play]; the last decision. */
    private fun playFor(seconds: Int, bufferedMs: Long = 60_000, needBps: Long? = need, file: Boolean = true) =
        (1..seconds).map { play(bufferedMs, needBps = needBps, file = file) }.last()

    /** The film stalls for [seconds]: buffering after the first frame, which the engine counts. */
    private fun stall(seconds: Int = 3, needBps: Long? = need, file: Boolean = true): StepDownCause? {
        stalls++
        return (1..seconds)
            .map {
                stalledMs += 1_000
                play(bufferedMs = 0, status = PlaybackStatus.Buffering(20), needBps = needBps, file = file)
            }
            .firstNotNullOfOrNull { it }
    }

    /** A sample of the speed the connection sustains while the player loads, now. */
    private fun speed(mbps: Long) = watch.speed(nowMs, mbps * 1_000_000)

    /** Past the first 15 s, on a connection measured at [mbps]. */
    private fun settledAt(mbps: Long) {
        speed(mbps)
        playFor(16)
    }

    // --- downloads behind the release -------------------------------------------------------------------------------

    @Test
    fun `downloads behind the release while the buffer drains under 20 s step down for the connection`() {
        settledAt(40)
        speed(40)

        assertEquals(StepDownCause.Connection, play(bufferedMs = 19_000))
    }

    @Test
    fun `with 20 s or more ahead nothing happens, however slow`() {
        settledAt(40)
        speed(40)

        assertNull(play(bufferedMs = 20_000))
    }

    @Test
    fun `what the storage buffer holds ahead counts, so minutes stored keep it playing however slow`() {
        settledAt(40)
        speed(40)
        nowMs += 1_000
        positionMs += 1_000
        val stored =
            NetworkDiagnostics(bufferedMs = 8_000, startupMs = 900, storageAhead = StorageAhead(1_700_000_000, 200_000))

        assertNull(watch.tick(WatchTick(nowMs, PlaybackStatus.Playing, positionMs, stored, need, file = true)))
    }

    @Test
    fun `a little stored ahead with little in memory still steps down`() {
        settledAt(40)
        speed(40)
        nowMs += 1_000
        positionMs += 1_000
        val stored =
            NetworkDiagnostics(bufferedMs = 8_000, startupMs = 900, storageAhead = StorageAhead(60_000_000, 7_000))

        val cause = watch.tick(WatchTick(nowMs, PlaybackStatus.Playing, positionMs, stored, need, file = true))

        assertEquals(StepDownCause.Connection, cause)
    }

    @Test
    fun `downloads that keep up never step down, even with little ahead`() {
        settledAt(90)
        speed(90)

        assertNull(play(bufferedMs = 8_000))
    }

    @Test
    fun `the rate is the last 20 seconds' and an older sample says nothing`() {
        settledAt(40)
        playFor(25)

        assertNull(play(bufferedMs = 8_000))
        assertEquals(40_000_000L, watch.liveSpeedBps(nowMs))
    }

    // --- stalls -----------------------------------------------------------------------------------------------------

    @Test
    fun `two stalls within 3 minutes step down`() {
        playFor(16)
        assertNull(stall())
        playFor(90)

        assertEquals(StepDownCause.Stalls, stall())
    }

    @Test
    fun `two stalls more than 3 minutes apart do not`() {
        playFor(16)
        stall()
        playFor(185)

        assertNull(stall())
    }

    // --- never ------------------------------------------------------------------------------------------------------

    @Test
    fun `never in the first 15 seconds after a start`() {
        speed(40)
        watch.newMedia()
        val first = (1..14).map { play(bufferedMs = 5_000) }

        assertEquals(List(14) { null }, first)
        speed(40)
        assertEquals(StepDownCause.Connection, playFor(2, bufferedMs = 5_000))
    }

    @Test
    fun `a start is seen in the engine's first frame, so a link opened again waits as well`() {
        settledAt(40)
        nowMs += 1_000
        val opening = NetworkDiagnostics(bufferedMs = 0, startupMs = null)
        watch.tick(WatchTick(nowMs, PlaybackStatus.Buffering(0), positionMs, opening, need, file = true))
        speed(40)

        assertNull(play(bufferedMs = 5_000))
        assertNull(playFor(13, bufferedMs = 5_000))
    }

    @Test
    fun `never in the first 15 seconds after a seek`() {
        settledAt(40)
        positionMs += 10 * 60_000
        speed(40)

        assertNull(playFor(14, bufferedMs = 5_000))
        speed(40)
        assertEquals(StepDownCause.Connection, playFor(2, bufferedMs = 5_000))
    }

    @Test
    fun `a seek back counts as a seek too`() {
        settledAt(40)
        positionMs -= 30_000
        speed(40)

        assertNull(playFor(14, bufferedMs = 5_000))
    }

    @Test
    fun `refilling after a seek is not a stall, and waits as a seek does`() {
        settledAt(40)
        (1..3).forEach { _ -> play(bufferedMs = 0, status = PlaybackStatus.Buffering(30)) }
        speed(40)

        assertNull(playFor(14, bufferedMs = 5_000))
    }

    @Test
    fun `while parallel downloading measures the host it is not settled, and its stalls don't count`() {
        settledAt(40)
        measuring = true
        speed(40)
        assertNull(stall())
        assertNull(playFor(30, bufferedMs = 5_000))
        assertNull(stall())

        measuring = false
        speed(40)
        assertNull(playFor(14, bufferedMs = 5_000))
        assertNull(stall())
        speed(40)

        assertEquals(StepDownCause.Connection, playFor(2, bufferedMs = 5_000))
    }

    @Test
    fun `never while paused`() {
        settledAt(40)
        speed(40)

        assertNull(play(bufferedMs = 5_000, status = PlaybackStatus.Paused))
    }

    @Test
    fun `a stall the viewer pauses through is not acted on`() {
        playFor(16)
        stall()
        playFor(30)
        stalls++

        assertNull(play(bufferedMs = 0, status = PlaybackStatus.Buffering(10)))
    }

    @Test
    fun `never more than once per 2 minutes`() {
        settledAt(40)
        speed(40)
        assertEquals(StepDownCause.Connection, play(bufferedMs = 8_000))
        watch.stepped(nowMs)

        val meanwhile =
            (1..119).map { second ->
                if (second % 10 == 0) speed(40)
                play(bufferedMs = 8_000)
            }
        speed(40)

        assertEquals(List(119) { null }, meanwhile)
        assertEquals(StepDownCause.Connection, play(bufferedMs = 8_000))
    }

    @Test
    fun `never for DASH, HLS or live`() {
        settledAt(40)
        speed(40)
        assertNull(play(bufferedMs = 8_000, file = false))

        assertNull(stall(file = false))
        playFor(10, file = false)
        assertNull(stall(file = false))
    }

    @Test
    fun `never when the release's bitrate is unknown`() {
        speed(40)
        playFor(16, needBps = null)
        speed(40)
        assertNull(play(bufferedMs = 8_000, needBps = null))

        assertNull(stall(needBps = null))
        playFor(10, needBps = null)
        assertNull(stall(needBps = null))
    }

    @Test
    fun `the live speed is the last 20 seconds' samples, else the latest one`() {
        speed(30)
        nowMs += 10_000
        speed(20)

        assertEquals(25_000_000L, watch.liveSpeedBps(nowMs))
        assertEquals(20_000_000L, watch.liveSpeedBps(nowMs + 15_000))
        assertNull(StallWatch().liveSpeedBps(nowMs))
    }
}
