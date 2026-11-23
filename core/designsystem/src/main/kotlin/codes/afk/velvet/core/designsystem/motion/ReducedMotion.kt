package codes.afk.velvet.core.designsystem.motion

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Whether the viewer has turned animations off: the animator duration scale at 0, which both the accessibility setting
 * "Remove animations" and the developer option set. Followed while the app runs, so a change applies to the next
 * transition.
 *
 * Compose already runs every clock-driven animation instantly at that scale. What it does not cover is the back
 * gesture, which drives a page by the finger: under reduced motion a back swipe is a plain cross-fade (Uta's rule), and
 * pages, tab changes and the hero's words simply land.
 *
 * One observer for the process, shared by everyone who asks: each page used to register its own.
 */
@Composable
public fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.applicationContext.contentResolver
    return remember(resolver) { AnimationScaleWatch.reducedFor(resolver) }.value
}

/**
 * Whether animations are off, followed from the first time anyone asks until the process goes. On the main thread. A
 * new resolver (a test's new application) starts it again.
 */
internal object AnimationScaleWatch {
    private var resolver: ContentResolver? = null
    private var observer: ContentObserver? = null
    private var reduced: MutableState<Boolean>? = null

    fun reducedFor(asking: ContentResolver): State<Boolean> {
        reduced
            ?.takeIf { resolver === asking }
            ?.let {
                return it
            }
        observer?.let { resolver?.unregisterContentObserver(it) }
        val state = mutableStateOf(animationsOff(asking))
        val watching =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    state.value = animationsOff(asking)
                }
            }
        asking.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            watching,
        )
        // A change between the first read and the registration.
        state.value = animationsOff(asking)
        resolver = asking
        observer = watching
        reduced = state
        return state
    }
}

private fun animationsOff(resolver: ContentResolver): Boolean =
    Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
