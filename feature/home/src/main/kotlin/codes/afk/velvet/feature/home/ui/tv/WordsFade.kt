package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Words that change with [target], cross-faded: the new [content] comes in as the old goes out, each over
 * [VelvetMotion.ArtMillis] from wherever it is, and what has gone out is dropped. Each is drawn straight onto the
 * screen at its opacity (`CompositingStrategy.ModulateAlpha`), never through a buffer of its own: lines of words, a
 * logo and a line of facts do not overlap, so that is the same picture as fading each whole, without an offscreen
 * buffer for every title in every frame of the fade.
 */
@Composable
internal fun <T> WordsFade(target: T, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val fade = remember { WordsFadeState(target) }
    LaunchedEffect(fade, target) { fade.to(target) }
    Box(modifier) {
        for (words in fade.shown) {
            key(words.target) {
                Box(
                    Modifier.graphicsLayer {
                        alpha = words.alpha.value
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    }
                ) {
                    content(words.target)
                }
            }
        }
    }
}

/** The words on screen, oldest first, each with its own opacity. */
@Stable
private class WordsFadeState<T>(initial: T) {
    class Words<T>(val target: T, val alpha: Animatable<Float, AnimationVector1D>)

    val shown = mutableStateListOf(Words(initial, Animatable(1f)))

    /** Whether words have been shown: until then there is nothing to fade from. */
    private var started = initial != null

    /**
     * Fades [target]'s words in (adding them if they are not on screen) and every other's out, then drops those. The
     * first words to come in over none (a null target) are simply there, as the first stage is.
     */
    suspend fun to(target: T) {
        if (!started) {
            if (target == null) return
            started = true
            shown[0] = Words(target, Animatable(1f))
            return
        }
        if (shown.none { it.target == target }) shown += Words(target, Animatable(0f))
        coroutineScope {
            for (words in shown.toList()) {
                launch {
                    words.alpha.animateTo(
                        if (words.target == target) 1f else 0f,
                        tween(VelvetMotion.ArtMillis, easing = VelvetMotion.standardEasing),
                    )
                }
            }
        }
        shown.removeAll { it.target != target }
    }
}
