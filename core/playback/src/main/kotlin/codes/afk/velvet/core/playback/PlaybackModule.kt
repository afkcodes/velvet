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
    fun playerControllerFactory(@ApplicationContext context: Context, logger: Logger): PlayerControllerFactory =
        PlayerControllerFactory { scope ->
            createPlayerController(context, scope, logger)
        }

    /** What this device plays, read once (each part the first time it is asked) and shared by every ranking. */
    @Provides
    @Singleton
    fun playbackCapabilities(@ApplicationContext context: Context): PlaybackCapabilities = deviceCapabilities(context)
}
