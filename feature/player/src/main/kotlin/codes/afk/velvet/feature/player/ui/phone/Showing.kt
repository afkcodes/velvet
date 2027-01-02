package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import codes.afk.velvet.core.designsystem.motion.Feel

/** What was last shown, kept so that it leaves as it was. Plain: composition writes it, nothing observes it. */
private class Last<T : Any>(var value: T?)

/**
 * Something that comes and goes on one of Uta's springs ([feel]): the controls, a moment's card, the start's art. While
 * [content] is set, [body] shows it; when it becomes null, [body] goes on showing what was last there until the spring
 * has taken it away. `progress` is 0 gone and 1 here: read it in a layer's block or a layout lambda, so nothing
 * recomposes while it moves. What is there at the first composition is simply there. For as long as it shows anything
 * it counts as drawn over the film ([over]).
 */
@Composable
internal fun <T : Any> Appearing(
    content: T?,
    feel: Feel,
    over: OverFilm,
    body: @Composable (shown: T, progress: () -> Float) -> Unit,
) {
    val anim = remember { Animatable(if (content != null) 1f else 0f) }
    val last = remember { Last(content) }
    if (content != null) last.value = content
    val here = content != null
    LaunchedEffect(here) { anim.animateTo(if (here) 1f else 0f, feel.progress()) }
    val visible by remember { derivedStateOf { anim.value > 0f } }
    val shown = content ?: last.value.takeIf { visible }
    if (shown != null) {
        DrawnOverFilm(over)
        body(shown) { anim.value }
    }
}

/**
 * What the phone's player draws over its film, counted while it is drawn: each layer that comes and goes ([Appearing]:
 * the controls, a moment, a card, a pill, the stats, a gesture's mark, the lock's hint) from the frame it appears to
 * the frame its fade has ended, the menus' sheet until it is down, and the picture-in-picture window, which leaves the
 * rest of the screen to other apps. The picture and its subtitles are not counted. The player's window holds the
 * display at the film's rate only while [filmAlone] (`PhonePlayerWindow`).
 */
@Stable
internal class OverFilm {
    private var drawn by mutableIntStateOf(0)

    /** Whether nothing is drawn over the film. */
    val filmAlone: Boolean
        get() = drawn == 0

    fun add() {
        drawn++
    }

    fun remove() {
        drawn--
    }
}

@Composable internal fun rememberOverFilm(): OverFilm = remember { OverFilm() }

/** Counts the caller as drawn over the film ([over]) for as long as it is in the composition. */
@Composable
internal fun DrawnOverFilm(over: OverFilm) {
    DisposableEffect(over) {
        over.add()
        onDispose { over.remove() }
    }
}
