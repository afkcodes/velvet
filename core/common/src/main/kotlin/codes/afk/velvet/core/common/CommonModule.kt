package codes.afk.velvet.core.common

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** What every other module injects: the real dispatchers and the real clocks. Tests replace them with fakes. */
@Module
@InstallIn(SingletonComponent::class)
internal object CommonModule {
    @Provides @IoDispatcher fun ioDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides @DefaultDispatcher fun defaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    /** Everything that stamps or compares time takes this, so tests can fix it. */
    @Provides @Singleton fun clock(): Clock = Clock.systemUTC()

    /**
     * What a start's steps are timed with (from the viewer's tap to the first frame): monotonic, so a change of the
     * wall clock never shows in a duration. Tests pass a `TestTimeSource`.
     */
    @Provides fun timeSource(): TimeSource.WithComparableMarks = TimeSource.Monotonic
}
