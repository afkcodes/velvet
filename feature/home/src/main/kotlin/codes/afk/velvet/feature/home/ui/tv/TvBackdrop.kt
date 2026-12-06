package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.HeroArt
import codes.afk.velvet.core.designsystem.component.Shade
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.artShades
import codes.afk.velvet.core.designsystem.perf.PerfSwitch
import codes.afk.velvet.core.designsystem.perf.PerfSwitches
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.ui.hasSettled
import codes.afk.velvet.core.ui.rememberArtwork
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Where the picture is anchored: object-position 70% 25% of the mockup, as an alignment bias (-1 to 1).
private val ArtAlignment = BiasAlignment(horizontalBias = 0.4f, verticalBias = -0.5f)

/** A picture that waits to come in makes the one coming in before it finish this fast (a button's focus change). */
private const val HURRY_MILLIS = VelvetMotion.FastMillis

/**
 * The art of the TV's Home: the title's backdrop fills the screen, under the shades on the left, along the bottom
 * behind the text and the row, and at the top under the bar. A new title's picture comes in over the old one once it
 * has loaded ([BackdropFade]). With no [url], or a picture that cannot be had, the page colour is here instead.
 *
 * It is opaque: whatever stands under it is never seen, so nothing under it is painted. It is the costliest thing a
 * frame of Home paints on a television, so it paints as little as it can: one picture at rest, two while one comes in
 * over the other (each straight onto the screen, never through a buffer of its own), and the shades in one pass. It is
 * a layer of its own, so a fade redraws only it, and nothing else on Home redraws it.
 */
@Composable
internal fun TvBackdrop(url: String?, modifier: Modifier = Modifier) {
    val fade = remember { BackdropFade(url) }
    val wanted = rememberUpdatedState(url)
    LaunchedEffect(fade) { fade.follow { wanted.value } }
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer()) {
        // Either goes only in the profile build's TV Home bisect (tools/tv-home-bisect.md).
        if (PerfSwitches.isOn(PerfSwitch.Backdrop)) {
            for (art in listOfNotNull(fade.shown, fade.coming, BackdropArt(url)).distinct()) {
                key(art) { BackdropPicture(art, fade, maxWidth, maxHeight) }
            }
        }
        if (PerfSwitches.isOn(PerfSwitch.Shades)) {
            Spacer(Modifier.fillMaxSize().artShades(TvHomeShades.Left, TvHomeShades.Bottom, TvHomeShades.Top))
        }
    }
}

/** Home's shades on a TV: behind the hero's words on the left, under the row, and under the top bar. */
private object TvHomeShades {
    val Left = Shade(ShadeEdge.Left, ArtShades.TvLeft)
    val Bottom = Shade(ShadeEdge.Bottom, ArtShades.TvBottom)
    val Top = Shade(ShadeEdge.Top, ArtShades.TvTop)
}

/**
 * One title's backdrop, loaded as soon as it is asked for and drawn once it is [BackdropFade.shown] or coming in: its
 * picture, or the page colour wherever there is none to draw (no address, still loading, or failed), told while
 * drawing.
 */
@Composable
private fun BackdropPicture(art: BackdropArt, fade: BackdropFade, width: Dp, height: Dp) {
    val url = art.url
    val painter = url?.let { rememberArtwork(it, width, height) }
    if (url != null && painter != null && painter.hasSettled()) {
        DisposableEffect(fade, url) {
            fade.settled += url
            onDispose { fade.settled -= url }
        }
    }
    if (art != fade.shown && art != fade.coming) return
    val alpha = { fade.alphaOf(art) }
    val orPage =
        Modifier.fillMaxSize().drawBehind {
            if (painter?.intrinsicSize?.isSpecified != true) drawRect(VelvetColors.page, alpha = alpha())
        }
    if (painter == null) Spacer(orPage) else HeroArt(painter, ArtShades.TvSoft, orPage, ArtAlignment, alpha)
}

/** What fills the backdrop for a title: the picture at [url], or the page colour when it is null. */
@Immutable internal data class BackdropArt(val url: String?)

/**
 * Which backdrops are drawn as the title changes: the one [shown] whole and, while a fade is under way, the one
 * [coming] in over it, rising from clear to opaque over [VelvetMotion.ArtMillis]. When the fade ends, the new one is
 * shown and the old one goes.
 *
 * A title's picture comes in once it has loaded or failed ([settled]), so a slow picture never fades in as nothing. One
 * asked for while another is coming in waits for it, and has it finish quickly ([HURRY_MILLIS]), so browsing fast never
 * draws more than two pictures: the backdrop's cost stays bounded however fast the remote is pressed. The first picture
 * is simply there.
 */
@Stable
internal class BackdropFade(initial: String?) {
    var shown: BackdropArt by mutableStateOf(BackdropArt(initial))
        private set

    var coming: BackdropArt? by mutableStateOf(null)
        private set

    /** The pictures that have loaded or failed: those ready to come in. Kept by the pictures themselves. */
    val settled: MutableSet<String> = mutableStateSetOf()

    private val progress = Animatable(1f)

    /** How opaque [art] is drawn: the one coming in as far as it has come, the one shown whole. Read while drawing. */
    fun alphaOf(art: BackdropArt): Float = if (art == coming) progress.value else 1f

    /** Brings in each title [wanted] gives, in turn, until cancelled. */
    suspend fun follow(wanted: () -> String?) {
        while (true) {
            val next = snapshotFlow { ready(wanted()) }.filterNotNull().first()
            comeIn(next, wanted)
        }
    }

    /** [url]'s backdrop, if it is not the one on screen (or coming in) and is ready to come in. */
    private fun ready(url: String?): BackdropArt? {
        val art = BackdropArt(url)
        val ready = url == null || url in settled
        return art.takeIf { ready && it != (coming ?: shown) }
    }

    private suspend fun comeIn(next: BackdropArt, wanted: () -> String?) {
        progress.snapTo(0f)
        coming = next
        coroutineScope {
            val hurry = launch {
                snapshotFlow { ready(wanted()) }.filterNotNull().first()
                progress.animateTo(1f, tween(HURRY_MILLIS, easing = VelvetMotion.standardEasing))
            }
            launch {
                progress.animateTo(1f, tween(VelvetMotion.ArtMillis, easing = VelvetMotion.standardEasing))
                hurry.cancel()
            }
        }
        shown = next
        coming = null
    }
}
