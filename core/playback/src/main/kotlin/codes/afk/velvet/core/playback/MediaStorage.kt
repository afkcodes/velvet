package codes.afk.velvet.core.playback

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import codes.afk.velvet.core.common.IoDispatcher
import codes.afk.velvet.core.common.Logger
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.InterruptedIOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The one storage buffer of the process: Media3's [SimpleCache] in `cacheDir/media`, the least recently used out first,
 * as large as the viewer's budget ([StorageBudget]). It is opened on [io] the first time anything needs it (its index
 * is a database on disk), never on the main thread, and stays open for the process.
 *
 * Players [acquire] it while they are open and [release] it when they close, because a player reads and writes it on
 * its loading thread and its read-ahead on [io]: it is emptied ([clear]) or rebuilt at a new budget only while none is.
 * A budget chosen while a player is open applies when the last one closes.
 */
@OptIn(UnstableApi::class)
@Singleton
internal class MediaStorage
@Inject
constructor(
    @ApplicationContext private val context: Context,
    private val budget: StorageBudget,
    @IoDispatcher val io: CoroutineDispatcher,
    private val logger: Logger,
) : StorageBuffer {
    private val scope = CoroutineScope(SupervisorJob() + io)
    private val lock = Mutex()
    private val started = AtomicBoolean()
    private val firstOpening = CompletableFuture<Unit>()
    private val users = AtomicInteger()
    private val database by lazy { StandaloneDatabaseProvider(context) }
    private val mutableState = MutableStateFlow(StorageBufferState())
    @Volatile private var cache: SimpleCache? = null
    @Volatile private var wantedBytes = 0L

    /** The budget the open cache was built with; 0 while none is open. */
    @Volatile
    var budgetBytes: Long = 0L
        private set

    override val state: StateFlow<StorageBufferState> = mutableState.asStateFlow()

    /** Starts following the budget, which opens the cache; later calls do nothing. */
    fun open() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            try {
                budget
                    .bytes()
                    .distinctUntilChanged()
                    .catch { logger.warn(TAG, "the budget could not be read (${it.javaClass.simpleName})") }
                    .collect { bytes ->
                        wantedBytes = bytes
                        lock.withLock { fitBudget() }
                        firstOpening.complete(Unit)
                    }
            } finally {
                firstOpening.complete(Unit)
            }
        }
    }

    /**
     * The cache, or null when it can't be opened, waiting at most [timeoutMs] for it to open. Blocks: for the player's
     * loading thread, never the main one.
     */
    fun cacheWithin(timeoutMs: Long): Cache? {
        open()
        return try {
            firstOpening.get(timeoutMs, TimeUnit.MILLISECONDS)
            cache
        } catch (_: TimeoutException) {
            null
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            throw InterruptedIOException()
        }
    }

    /** The cache, or null when it can't be opened; suspends until it has opened. */
    suspend fun cache(): Cache? {
        open()
        firstOpening.await()
        return cache
    }

    /** A player has opened: the buffer is in use until it [release]s it. */
    fun acquire() {
        open()
        users.incrementAndGet()
        mutableState.update { it.copy(inUse = true) }
    }

    /** A player has closed; once [running] (its read-ahead) has stopped, it no longer uses the buffer. */
    fun release(running: Job?) {
        scope.launch {
            running?.join()
            if (users.decrementAndGet() == 0) {
                mutableState.update { it.copy(inUse = false) }
                lock.withLock { fitBudget() }
            }
        }
    }

    /**
     * Drops what is kept under [key] once [running] (its read-ahead) has stopped and the player's own load, which ends
     * by itself as the player stops, has let go of it ([LET_GO_MS]).
     */
    fun drop(key: String, running: Job?) {
        scope.launch {
            running?.join()
            delay(LET_GO_MS)
            lock.withLock { cache?.removeResource(key) }
        }
    }

    override suspend fun refresh() {
        val open = cache()
        val used = withContext(io) { open?.cacheSpace }
        mutableState.update { it.copy(usedBytes = used) }
    }

    override suspend fun clear() {
        cache()
        withContext(io) {
            lock.withLock {
                val open = cache
                if (users.get() == 0 && open != null) open.keys.toList().forEach(open::removeResource)
            }
        }
        refresh()
    }

    // Under the lock, on io: opens the cache, or reopens it at a new budget while no player uses it.
    private fun fitBudget() {
        val open = cache
        if (wantedBytes == 0L) return
        if (open != null && (budgetBytes == wantedBytes || users.get() > 0)) return
        open?.release()
        cache = null
        budgetBytes = 0
        cache = build(wantedBytes)
    }

    private fun build(bytes: Long): SimpleCache? {
        val built = SimpleCache(File(context.cacheDir, FOLDER), LeastRecentlyUsedCacheEvictor(bytes), database)
        return try {
            built.checkInitialization()
            budgetBytes = bytes
            built
        } catch (e: Cache.CacheException) {
            logger.warn(TAG, "the storage buffer could not be opened (${e.javaClass.simpleName}); playing without it")
            built.release()
            null
        }
    }

    private companion object {
        const val TAG = "StorageBuffer"
        const val FOLDER = "media"

        /** How long a stopped player's last load may take to let go of the file it was writing. */
        const val LET_GO_MS = 500L
    }
}
