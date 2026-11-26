package codes.afk.velvet.core.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.model.HostConnections
import codes.afk.velvet.core.model.ParallelDownloading
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** When the tests' hosts were measured, and the time they are asked. */
internal val TEST_NOW: Instant = Instant.parse("2026-11-26T20:00:00Z")

/** The host of [FIRST_LINK], which parallel downloading learns by. */
internal const val TEST_HOST = "dl.debrid.example"

/** The viewer's [choice] and the [hosts] remembered between runs, in memory. */
internal class FakeParallelDownloadsMemory(choice: ParallelDownloading = ParallelDownloading.Automatic) :
    ParallelDownloadsMemory {
    val choice = MutableStateFlow(choice)
    val hosts = MutableStateFlow<Map<String, HostConnections>>(emptyMap())

    override fun choice(): Flow<ParallelDownloading> = choice

    override suspend fun remembered(host: String): HostConnections? = hosts.value[host]

    override suspend fun remember(host: String, learned: HostConnections) = hosts.update { it + (host to learned) }
}

/** A logger a test can wait on: every line, as it is logged. */
internal class WatchedLogger : Logger {
    val lines = MutableStateFlow(emptyList<String>())

    override fun debug(tag: String, message: String) = lines.update { it + "$tag: $message" }

    override fun warn(tag: String, message: String) = lines.update { it + "$tag: $message" }
}

/** Parallel downloading over [memory], at [TEST_NOW]. */
internal fun parallelDownloads(memory: ParallelDownloadsMemory = FakeParallelDownloadsMemory()) =
    ParallelDownloads(memory, Clock.fixed(TEST_NOW, ZoneOffset.UTC))

/** Parallel downloading turned off: every read-ahead runs one connection, as before it. */
internal fun oneConnection() = parallelDownloads(FakeParallelDownloadsMemory(ParallelDownloading.Off))

/**
 * The test file served by a pretend server whose connections each wait at a gate before every read that brings bytes,
 * until the test lets reads through ([pass]), oldest waiting first. So the test decides how many bytes come, and when:
 * a read a connection each second is a server capping each connection, a read a second in all a line that is the limit.
 * Reads are [READ_BYTES], 16 a piece. [refuseExtra] answers a connection opened while another is open with that status.
 * [meter] counts what it sends, as the download meter does on the real HTTP source. (Media3's fake data source keeps
 * its place in the data it shares, so it can't serve several connections at once.)
 */
@OptIn(UnstableApi::class)
internal class GatedServer : DataSource.Factory {
    private val lock = ReentrantLock()
    private val changed = lock.newCondition()
    private var arrived = 0L
    private var allowed = 0L
    private var through = 0L
    private var free = false
    private var openNow = 0
    private val opened = mutableListOf<Long>()

    /** When set, a connection opened while another is open is answered with this status. */
    @Volatile var refuseExtra: Int? = null

    val meter = DownloadMeter()

    override fun createDataSource(): DataSource = Gated().apply { addTransferListener(meter) }

    /** Lets [reads] more reads through, to the connections waiting longest first. */
    fun pass(reads: Int) = lock.withLock {
        allowed += reads
        changed.signalAll()
    }

    /** Waits until every read let through is made and [connections] wait: 20 s at most, as a full check is slow. */
    fun settle(connections: Int) = lock.withLock {
        var left = TimeUnit.SECONDS.toNanos(SETTLE_SECONDS)
        while (arrived - through != connections.toLong() || through < allowed) {
            check(left > 0) {
                "${arrived - through} connections wait, not $connections; ${allowed - through} reads due"
            }
            left = changed.awaitNanos(left)
        }
    }

    /** Where each connection opened since the last call began, in order. */
    fun opened(): List<Long> = lock.withLock {
        val made = opened.toList()
        opened.clear()
        made
    }

    /** Opens the gate for good, so whatever still downloads goes on to its end. */
    fun free() = lock.withLock {
        free = true
        changed.signalAll()
    }

    private fun gate() = lock.withLock {
        val ticket = arrived++
        changed.signalAll()
        while (ticket >= allowed && !free) changed.await()
        through++
        changed.signalAll()
    }

    private inner class Gated : BaseDataSource(/* isNetwork= */ true) {
        private var uri: Uri? = null
        private var position = 0L
        private var remaining = 0L
        private var open = false

        override fun open(dataSpec: DataSpec): Long {
            transferInitializing(dataSpec)
            lock.withLock {
                opened += dataSpec.position
                refuseExtra?.takeIf { openNow > 0 }?.let { throw refusal(it, dataSpec) }
                openNow++
            }
            open = true
            uri = dataSpec.uri
            position = dataSpec.position
            remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) testFile.size - position else dataSpec.length
            transferStarted(dataSpec)
            return remaining
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            val count = minOf(length.toLong(), remaining, READ_BYTES).toInt()
            if (count == 0) return if (length == 0) 0 else C.RESULT_END_OF_INPUT
            gate()
            System.arraycopy(testFile, position.toInt(), buffer, offset, count)
            position += count
            remaining -= count
            bytesTransferred(count)
            return count
        }

        override fun getUri(): Uri? = uri

        override fun close() {
            uri = null
            if (!open) return
            open = false
            lock.withLock { openNow-- }
            transferEnded()
        }
    }

    private companion object {
        const val READ_BYTES = TEST_PIECE / 16
        const val SETTLE_SECONDS = 20L

        fun refusal(status: Int, dataSpec: DataSpec) =
            HttpDataSource.InvalidResponseCodeException(status, null, null, emptyMap(), dataSpec, ByteArray(0))
    }
}
