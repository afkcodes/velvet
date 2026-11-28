package codes.afk.velvet.core.playback

import android.content.Context
import codes.afk.velvet.core.common.Logger
import codes.afk.velvet.core.model.PlaybackCapabilities
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object PlaybackModule {
    @Provides
    fun playerControllerFactory(
        @ApplicationContext context: Context,
        logger: Logger,
        storage: MediaStorage,
        parallel: ParallelDownloads,
        warmer: StorageWarmer,
        redirects: RedirectMemory,
    ): PlayerControllerFactory = PlayerControllerFactory { scope ->
        createPlayerController(context, scope, logger, StorageFill(storage, parallel, warmer), redirects)
    }

    /** The process's one storage buffer, as Settings sees it. Its budget comes from the app ([StorageBudget]). */
    @Provides fun storageBuffer(storage: MediaStorage): StorageBuffer = storage

    /** The process's one warm-up, which gets a start ready in the storage buffer before the player opens it. */
    @Provides fun startWarmer(warmer: StorageWarmer): StartWarmer = warmer

    /** What this device plays, read once (each part the first time it is asked) and shared by every ranking. */
    @Provides
    @Singleton
    fun playbackCapabilities(@ApplicationContext context: Context): PlaybackCapabilities = deviceCapabilities(context)
}
