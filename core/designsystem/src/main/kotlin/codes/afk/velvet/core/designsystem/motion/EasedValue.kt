package codes.afk.velvet.core.designsystem.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * A value that eases to its target on a CSS timing, read in the draw phase: the design's `transition: color .25s ease`.
 *
 * It costs nothing until its target first changes: no animation and no coroutine until then, only the one small object.
 */
@Stable
internal class EasedValue(initial: Float) {
    private var anim: Animatable<Float, *>? by mutableStateOf(null)

    // Plain: composition compares against it, and must not be asked again when it moves.
    private var rest = initial

    /** Where it stands. Read in a draw lambda or a layer's block. */
    val value: Float
        get() = anim?.value ?: rest

    /** True once it has had to move at all. */
    var moved: Boolean = false
        private set

    fun target(next: Float) {
        if (next != rest) moved = true
    }

    suspend fun easeTo(next: Float, ms: Int, easing: Easing) {
        val animatable = anim ?: Animatable(rest).also { anim = it }
        rest = next
        animatable.animateTo(next, tween(ms, easing = easing))
    }
}

/** [EasedValue] for [target], moving over [ms] on [easing] when it changes. */
@Composable
internal fun rememberEased(target: Float, ms: Int, easing: Easing = Css.Ease): EasedValue {
    val eased = remember { EasedValue(target) }
    eased.target(target)
    if (eased.moved) LaunchedEffect(target) { eased.easeTo(target, ms, easing) }
    return eased
}

/**
 * This glyph coming in on [Feels.Press] each time [key] changes, never at first: Uta's `pop1`, the like that pops from
 * .6 when a song is kept. Velvet's My List check pops the same way.
 *
 * @param fromScale where it pops from.
 */
@Composable
public fun Modifier.popOnChange(key: Any?, fromScale: Float): Modifier {
    val pop = remember { GlyphPop(key) }
    if (pop.changedTo(key)) LaunchedEffect(key) { pop.run() }
    return if (pop.ever) {
        graphicsLayer {
            scaleX = fromScale + (1f - fromScale) * pop.value
            scaleY = scaleX
        }
    } else {
        this
    }
}

@Stable
private class GlyphPop(private var key: Any?) {
    private val anim = Animatable(1f)
    var ever by mutableStateOf(false)
        private set

    val value: Float
        get() = anim.value

    fun changedTo(next: Any?): Boolean {
        if (next != key) {
            key = next
            ever = true
        }
        return ever
    }

    suspend fun run() {
        anim.snapTo(0f)
        anim.animateTo(1f, Feels.Press.progress())
    }
}

/**
 * This content fading in over [Arrives] when it comes to be [shown] after the screen first drew it without it: a hero's
 * quality badges landing. Content there from the start is simply there. It costs nothing until it first changes.
 */
@Composable
public fun Modifier.arrivesWhen(shown: Boolean): Modifier {
    val eased = rememberEased(if (shown) 1f else 0f, Arrives.MS, Css.EaseOutCubic)
    return if (eased.moved) graphicsLayer { alpha = eased.value } else this
}

/**
 * Whether what is on screen now took the place of a placeholder this screen showed: [placeholder] was true at some
 * point and is not now. Remembered plainly, so asking changes nothing.
 */
@Composable
public fun rememberArrivedAfter(placeholder: Boolean): Boolean {
    val seen = remember { BooleanArray(1) }
    if (placeholder) seen[0] = true
    return seen[0] && !placeholder
}

/**
 * Content that took a placeholder's place fading in over [Arrives], once, as Uta's data lands: no pop-in. [arrived]
 * comes from [rememberArrivedAfter]; content that was never waited for is simply there.
 */
@Composable
public fun Modifier.arrival(arrived: Boolean): Modifier {
    if (!arrived) return this
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, Arrives.fade()) }
    return graphicsLayer { alpha = shown.value }
}
