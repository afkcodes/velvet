package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import codes.afk.velvet.core.designsystem.motion.Feel

/** What was last shown, kept so that it leaves as it was. Plain: composition writes it, nothing observes it. */
private class Last<T : Any>(var value: T?)

/**
 * Something that comes and goes on one of Uta's springs ([feel]): a panel sliding in, a popover rising, a card fading.
 * While [content] is set, [body] shows it; when it becomes null, [body] goes on showing what was last there until the
 * spring has taken it away. `progress` is 0 gone and 1 here: read it in a layer's block or a layout lambda, so nothing
 * recomposes while it moves. What is there at the first composition is simply there.
 */
@Composable
internal fun <T : Any> Appearing(content: T?, feel: Feel, body: @Composable (shown: T, progress: () -> Float) -> Unit) {
    val anim = remember { Animatable(if (content != null) 1f else 0f) }
    val last = remember { Last(content) }
    if (content != null) last.value = content
    val here = content != null
    LaunchedEffect(here) { anim.animateTo(if (here) 1f else 0f, feel.progress()) }
    val visible by remember { derivedStateOf { anim.value > 0f } }
    val shown = content ?: last.value.takeIf { visible }
    if (shown != null) body(shown) { anim.value }
}
