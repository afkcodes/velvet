package codes.afk.velvet.core.playback

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.common.traced
import codes.afk.velvet.core.model.PlaybackRequest
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/**
 * The process's [StartWarmer]: a dry run of the start ([StartDryRun]) through the storage buffer, so what the start
 * reads is stored under the release's key ([StorageKeys], the key the player's media item carries), its link opened
 * through the process's [redirects] so the player goes straight to where it leads. The add-on's request headers go with
 * it exactly as the player sends them ([StreamHeaders]).
 *
 * One warm-up at a time: a new one stops the one under way, and the player stops one of the media it prepares
 * ([yieldTo]); what either stored stays. It writes through Media3's cache, which hands a stretch to one writer at a
 * time and reads a stretch someone else holds from the network without storing it, so it never writes over what a
 * player or its read-ahead holds. The buffer's least-recently-used rule keeps it within the budget.
 *
 * Its link gets [SILENT_MS] to connect and to answer each read ([network], Media3's HTTP source): a resolver that is
 * quiet longer marks the release [Warmed.Silent].
 */
@OptIn(UnstableApi::class)
@Singleton
internal class StorageWarmer(
    private val storage: MediaStorage,
    private val redirects: RedirectMemory,
    private val logger: Logger,
    private val network: DataSource.Factory,
) : StartWarmer {
    @Inject
    constructor(
        storage: MediaStorage,
        redirects: RedirectMemory,
        logger: Logger,
    ) : this(storage, redirects, logger, ExoPlayers.http(SILENT_MS, SILENT_MS))

    private class Running(val key: String, val job: Job)

    // Guards the warm-up under way; nothing blocks while it is held.
    private val lock = Any()
    private var running: Running? = null

    override fun keeps(request: PlaybackRequest): Boolean = StorageKeys.of(request) != null

    override suspend fun warm(request: PlaybackRequest, depth: WarmDepth, besidePlayer: Boolean): Warmed {
        val key = StorageKeys.of(request)
        val cache = key?.let { storage.cache() }
        if (key == null || cache == null) return Warmed.Skipped
        if (!besidePlayer) storage.state.first { !it.inUse }
        return coroutineScope {
            val work = async(storage.io) { fetch(request, key, cache, depth) }
            replace(Running(key, work.job))
            // A player opening takes the network and the storage buffer: the title page's warm-up stops for it.
            val playerOpens =
                if (besidePlayer) null else launch { storage.state.first { it.inUse }.also { work.cancel() } }
            work.join()
            playerOpens?.cancel()
            synchronized(lock) { if (running?.job === work.job) running = null }
            if (work.isCancelled) Warmed.Stopped else work.await()
        }
    }

    /** The player prepares the media stored under [key]: a warm-up of it stops, and the player reads what it stored. */
    fun yieldTo(key: String) {
        synchronized(lock) { running?.takeIf { it.key == key }?.job?.cancel() }
    }

    private fun replace(next: Running) {
        val previous = synchronized(lock) { running.also { running = next } }
        previous?.job?.cancel()
    }

    // On the IO dispatcher: blocking reads, stopped between them once the warm-up is cancelled.
    @Suppress("TooGenericExceptionCaught") // See the catch below.
    private suspend fun fetch(request: PlaybackRequest, key: String, cache: Cache, depth: WarmDepth): Warmed {
        val job = currentCoroutineContext().job
        val headers = StreamHeaders().apply { use(request) }
        val upstream = headers.wrap(RedirectingSource.Factory(network, redirects, logger))
        val source = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(upstream).createDataSource()
        val run = StartDryRun(source, request.url.toUri(), key, ChapterReadingExtractorsFactory()) { !job.isActive }
        val startedMs = SystemClock.elapsedRealtime()
        val mediaUs = if (depth == WarmDepth.Start) StartDryRun.MEDIA_US else 0
        return try {
            // Traced with how deep it reads: the subtitles it parses on the way (`media.subtitle.parse`) are inside.
            val outcome =
                traced({ "warm.dryRun ${depth.name.lowercase(Locale.ROOT)}" }) {
                    run.run(request.startPositionMs * US_PER_MS, mediaUs)
                }
            if (job.isActive) logger.debug(TAG, readyWords(outcome, SystemClock.elapsedRealtime() - startedMs))
            Warmed.Ready
        } catch (e: IOException) {
            e.warmed().also { logger.debug(TAG, "${it.name.lowercase(Locale.ROOT)} (${e.javaClass.simpleName})") }
        } catch (e: RuntimeException) {
            // Media3's extractors throw unchecked exceptions on input they don't expect; the player's loader catches
            // them as load errors, and a warm-up must never take the app down for one either.
            logger.warn(TAG, "failed (${e.javaClass.simpleName})")
            Warmed.Failed
        }
    }

    companion object {
        /** How long a link may stay quiet, connecting or answering a read, before its release counts as silent. */
        const val SILENT_MS: Int = 6_000

        private const val TAG = "WarmUp"
        private const val US_PER_MS = 1_000L
    }
}

/** A refusal that won't come back marks the release dead, and so does a link that answered nothing in time. */
@OptIn(UnstableApi::class)
private fun IOException.warmed(): Warmed {
    val causes = generateSequence<Throwable>(this) { it.cause }
    val status = causes.filterIsInstance<InvalidResponseCodeException>().firstOrNull()?.responseCode
    return when {
        status != null && !RetryPolicy.isTransient(status) -> Warmed.Refused
        causes.any { it is SocketTimeoutException } -> Warmed.Silent
        else -> Warmed.Failed
    }
}

private const val BYTES_PER_MB = 1_000_000.0
private const val MS_PER_SECOND = 1_000.0

/** "ready in 1.8 s: 1.2 MB of header and index, 9.4 MB of media". */
private fun readyWords(outcome: StartDryRun.Outcome, ms: Long): String =
    String.format(
        Locale.ROOT,
        "ready in %.1f s: %.1f MB of header and index, %.1f MB of media",
        ms / MS_PER_SECOND,
        outcome.indexBytes / BYTES_PER_MB,
        outcome.mediaBytes / BYTES_PER_MB,
    )
