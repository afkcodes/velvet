package codes.afk.velvet

import android.content.Context
import android.util.Log
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.network.AppVersion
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
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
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
 * What the application provides to the graph: how to log, which version it is, and the storage buffer's budget, which
 * the player's module reads from the viewer's choice without knowing the data layer.
 */
@Module
@InstallIn(SingletonComponent::class)
internal object AppModule {
    @Provides fun logger(): Logger = AndroidLogger

    @Provides @AppVersion fun appVersion(): String = BuildConfig.VERSION_NAME

    @Provides
    fun storageBudget(preferences: PreferencesRepository): StorageBudget = StorageBudget {
        preferences.preferences.map { it.playback.storageBuffer.bytes }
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
