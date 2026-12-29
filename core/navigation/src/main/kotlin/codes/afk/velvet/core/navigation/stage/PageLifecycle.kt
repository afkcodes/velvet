package codes.afk.velvet.core.navigation.stage

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * The lifecycle a page's content sees: its host's, held at [Lifecycle.State.CREATED] while [shown] says the page is not
 * on screen. A page out of view stays composed so that going back to it composes nothing, but it is not placed, so it
 * must not change either: what it collects with the lifecycle (`collectAsStateWithLifecycle`) stops, and a change it
 * could not show never recomposes it. Each such change asked the window for a frame, and on a phone playing a film one
 * frame is enough to turn the display from the film's rate to 60 Hz for a second (the progress saved every 10 s, on the
 * Home page under the player).
 *
 * [shown] is read in a snapshot flow, never in composition, so a page coming into view or leaving it composes nothing.
 */
@Composable
internal fun rememberPageLifecycle(shown: () -> Boolean): LifecycleOwner {
    val host = LocalLifecycleOwner.current
    val page = remember(host) { PageLifecycleOwner(host, Snapshot.withoutReadObservation(shown)) }
    DisposableEffect(page) {
        page.attach()
        onDispose(page::detach)
    }
    val showing by rememberUpdatedState(shown)
    LaunchedEffect(page) { snapshotFlow { showing() }.collect { page.shown = it } }
    return page
}

/** A lifecycle that follows [host]'s, no further than created while the page is not [shown]. */
internal class PageLifecycleOwner(private val host: LifecycleOwner, shown: Boolean) : LifecycleOwner {
    private val registry = LifecycleRegistry(this)
    private val follow = LifecycleEventObserver { _, _ -> update() }

    override val lifecycle: Lifecycle
        get() = registry

    var shown: Boolean = shown
        set(value) {
            if (field == value) return
            field = value
            update()
        }

    fun attach() = host.lifecycle.addObserver(follow)

    /** The page has left the composition: it is destroyed, whatever its host does next. */
    fun detach() {
        host.lifecycle.removeObserver(follow)
        if (registry.currentState != Lifecycle.State.INITIALIZED) registry.currentState = Lifecycle.State.DESTROYED
    }

    private fun update() {
        if (registry.currentState == Lifecycle.State.DESTROYED) return
        val hosted = host.lifecycle.currentState
        val most = if (shown) Lifecycle.State.RESUMED else Lifecycle.State.CREATED
        registry.currentState = minOf(hosted, most)
    }
}
