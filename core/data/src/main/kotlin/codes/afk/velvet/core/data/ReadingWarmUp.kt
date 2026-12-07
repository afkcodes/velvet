package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.warmUpReading
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.model.PlaybackCapabilities
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * How long after Home's first content reading is warmed up: Home's first frames and the first images it loads come
 * first, and the viewer rarely opens a title sooner.
 */
internal const val WARM_UP_AFTER_MILLIS = 2_000L

/**
 * Gets reading streams ready while the viewer browses (`warmUpReading`): in a fresh process the first title opened paid
 * seconds to build reading's patterns and tables and to load the platform's own, on a television.
 */
public interface ReadingWarmUp {
    /**
     * Home has shown its first content: reading is warmed up a moment later ([WARM_UP_AFTER_MILLIS]) in the background,
     * once in the process. Main-safe, and does nothing when called again.
     */
    public fun afterFirstContent()
}

/**
 * [ReadingWarmUp] on the default dispatcher, in a scope of its own, so that leaving Home doesn't stop it. [warm] is
 * `warmUpReading` on this [device]; the tests count it.
 */
@Singleton
internal class DefaultReadingWarmUp
internal constructor(
    private val device: PlaybackCapabilities,
    defaultDispatcher: CoroutineDispatcher,
    private val warm: (PlaybackCapabilities) -> Unit,
) : ReadingWarmUp {
    @Inject
    constructor(
        device: PlaybackCapabilities,
        @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
    ) : this(device, defaultDispatcher, ::warmUpReading)

    private val scope = CoroutineScope(SupervisorJob() + defaultDispatcher)
    private val started = AtomicBoolean(false)

    override fun afterFirstContent() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            delay(WARM_UP_AFTER_MILLIS)
            warm(device)
        }
    }
}
