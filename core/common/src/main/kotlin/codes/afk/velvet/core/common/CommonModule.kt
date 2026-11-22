package codes.afk.velvet.core.common

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** What every other module injects: the real dispatchers and the real clock. Tests replace them with fakes. */
@Module
@InstallIn(SingletonComponent::class)
internal object CommonModule {
    @Provides @IoDispatcher fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides @DefaultDispatcher fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    /** Everything that stamps or compares time takes this, so tests can fix it. */
    @Provides @Singleton fun clock(): Clock = Clock.systemUTC()
}
