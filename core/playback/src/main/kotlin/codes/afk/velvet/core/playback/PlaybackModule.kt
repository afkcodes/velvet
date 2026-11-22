package codes.afk.velvet.core.playback

import android.content.Context
import codes.afk.velvet.core.common.Logger
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal object PlaybackModule {
    @Provides
    fun playerControllerFactory(@ApplicationContext context: Context, logger: Logger): PlayerControllerFactory =
        PlayerControllerFactory { scope ->
            createPlayerController(context, scope, logger)
        }
}
