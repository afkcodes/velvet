package codes.afk.velvet

import android.content.Context
import android.util.Log
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.data.HostConnectionsRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.model.HostConnections
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.network.AppVersion
import codes.afk.velvet.core.network.TmdbCacheFolder
import codes.afk.velvet.core.playback.ParallelDownloadsMemory
import codes.afk.velvet.core.playback.StorageBudget
import codes.afk.velvet.core.ui.ArtworkAnalysis
import codes.afk.velvet.core.ui.CoilArtworkAnalysis
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.io.IOException
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath

private const val LOG_TAG_PREFIX = "Velvet/"

/** Logs through `android.util.Log`, tagged `Velvet/<tag>`. Messages are secret-free by the callers' contract. */
private object AndroidLogger : Logger {
    override fun debug(tag: String, message: String) {
        Log.d("$LOG_TAG_PREFIX$tag", message)
    }

    override fun warn(tag: String, message: String) {
        Log.w("$LOG_TAG_PREFIX$tag", message)
    }
}

/**
 * What the application provides to the graph: how to log, which version it is, where TMDB's answers are kept, and what
 * the player's module reads from the data layer without knowing it: the storage buffer's budget, and parallel
 * downloading's choice and hosts.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object AppModule {
    @Provides fun logger(): Logger = AndroidLogger

    @Provides @AppVersion fun appVersion(): String = BuildConfig.VERSION_NAME

    @Provides
    @TmdbCacheFolder
    fun tmdbCacheFolder(@ApplicationContext context: Context): File = context.cacheDir.resolve("tmdb")

    @Provides
    fun storageBudget(preferences: PreferencesRepository): StorageBudget = StorageBudget {
        preferences.preferences.map { it.playback.storageBuffer.bytes }
    }

    @Provides
    fun parallelDownloadsMemory(
        preferences: PreferencesRepository,
        hosts: HostConnectionsRepository,
    ): ParallelDownloadsMemory =
        object : ParallelDownloadsMemory {
            // A choice that can't be read is the default, so the read-ahead never fails over it.
            override fun choice(): Flow<ParallelDownloading> =
                preferences.preferences
                    .map { it.playback.parallelDownloading }
                    .catch { if (it is IOException) emit(ParallelDownloading.Automatic) else throw it }

            override suspend fun remembered(host: String): HostConnections? = hosts.remembered(host)

            override suspend fun remember(host: String, learned: HostConnections) = hosts.remember(host, learned)
        }
}

/**
 * Artwork loading: one loader for the app, on the app's one HTTP client (taken lazily: Coil asks for it on its own IO
 * dispatcher, so building it never happens on the main thread), and what is learned from the pictures.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object ImageModule {
    /**
     * Artwork is decoded at its display size, so the cache holds a share of the app's memory budget, not of the heap.
     */
    private const val MEMORY_SHARE = 0.15

    private const val DISK_BYTES = 100L * 1024 * 1024

    @Provides
    @Singleton
    fun imageLoader(@ApplicationContext context: Context, client: Lazy<OkHttpClient>): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { client.get() })) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, MEMORY_SHARE).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("artwork").toOkioPath())
                    .maxSizeBytes(DISK_BYTES)
                    .build()
            }
            .build()

    @Provides
    @Singleton
    fun artworkAnalysis(
        @ApplicationContext context: Context,
        imageLoader: ImageLoader,
        @DefaultDispatcher dispatcher: CoroutineDispatcher,
    ): ArtworkAnalysis = CoilArtworkAnalysis(context, imageLoader, dispatcher)
}
