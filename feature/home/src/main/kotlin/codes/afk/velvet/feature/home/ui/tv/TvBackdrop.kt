package codes.afk.velvet.feature.home.ui.tv

import android.os.Build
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.HeroArt
import codes.afk.velvet.core.designsystem.component.Shade
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.artShades
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.ui.BackdropBaking
import codes.afk.velvet.core.ui.BackdropLook
import codes.afk.velvet.core.ui.hasSettled
import codes.afk.velvet.core.ui.rememberBackdropArt
import codes.afk.velvet.core.ui.rememberBackdropPixels
import codes.afk.velvet.core.ui.rememberBakedBackdrop
import codes.afk.velvet.feature.home.FOCUS_REST_MILLIS
import kotlin.coroutines.CoroutineContext
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A picture that waits to come in makes the one coming in before it finish this fast (a button's focus change). */
private const val HURRY_MILLIS = VelvetMotion.FastMillis

/**
 * The art of the TV's Home: the title's backdrop fills the screen, under the shades on the left, along the bottom
 * behind the text and the row, and at the top under the bar. A new title's picture comes in over the old one once it is
 * ready ([BackdropFade]). With no [url], or a picture that cannot be had, the page colour is here instead.
 *
 * It is opaque: whatever stands under it is never seen, so nothing under it is painted. It is the costliest thing a
 * frame of Home paints on a television, so it paints as little as it can: one picture at rest, two while one comes in
 * over the other, each straight onto the screen, never through a buffer of its own. Below Android 12, where the art has
 * no soft focus, each picture is baked with its shades into one opaque bitmap ([BakedPicture]), so a frame at rest
 * paints the screen once; from Android 12 the art and its soft focus are drawn live under the shades, in one pass
 * ([LivePicture]). It is a layer of its own, so a fade redraws only it, and nothing else on Home redraws it.
 *
 * [baking] is where the baked pictures are made: off the main thread (a test passes its own).
 */
@Composable
internal fun TvBackdrop(url: String?, modifier: Modifier = Modifier, baking: CoroutineContext = BackdropBaking) {
    val fade = remember { BackdropFade(url) }
    val wanted = rememberUpdatedState(url)
    LaunchedEffect(fade) { fade.follow { wanted.value } }
    val baked = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
    BoxWithConstraints(modifier.fillMaxSize().graphicsLayer()) {
        val pixels = rememberBackdropPixels(maxWidth, maxHeight)
        for (art in listOfNotNull(fade.shown, fade.coming, BackdropArt(url)).distinct()) {
            key(art) {
                if (baked) BakedPicture(art, fade, pixels, baking) else LivePicture(art, fade, maxWidth, maxHeight)
            }
        }
        if (!baked) Spacer(Modifier.fillMaxSize().artShades(*TvHomeLook.shades.toTypedArray()))
    }
}

/**
 * Home's look on a TV: the art anchored at the mockup's object-position 70 % 25 %, under its shades behind the hero's
 * words on the left, under the row, and under the top bar.
 */
private val TvHomeLook =
    BackdropLook(
        BiasAlignment(horizontalBias = 0.4f, verticalBias = -0.5f),
        listOf(
            Shade(ShadeEdge.Left, ArtShades.TvLeft),
            Shade(ShadeEdge.Bottom, ArtShades.TvBottom),
            Shade(ShadeEdge.Top, ArtShades.TvTop),
        ),
    )

/**
 * One title's backdrop baked with its shades ([rememberBakedBackdrop]) at the size this device makes backdrops
 * ([pixels]), drawn scaled to the screen once it is [BackdropFade.shown] or coming in, or the page colour where there
 * is no picture. A title focus only passes over is never baked: it is baked once focus has rested on it
 * ([FOCUS_REST_MILLIS], as the hero waits for its details), unless it was baked a moment ago.
 */
@Composable
private fun BakedPicture(art: BackdropArt, fade: BackdropFade, pixels: IntSize, baking: CoroutineContext) {
    val url = art.url
    val asked = art != fade.shown && art != fade.coming
    val backdrop = url?.let {
        rememberBakedBackdrop(it, pixels, TvHomeLook, if (asked) FOCUS_REST_MILLIS else 0L, baking)
    }
    if (url != null && backdrop?.value != null) {
        DisposableEffect(fade, url) {
            fade.settled += url
            onDispose { fade.settled -= url }
        }
    }
    if (asked) return
    val alpha = { fade.alphaOf(art) }
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val picture = backdrop?.value?.picture
            if (picture == null) {
                drawRect(VelvetColors.page, alpha = alpha())
            } else {
                drawImage(
                    picture,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    alpha = alpha(),
                    filterQuality = FilterQuality.Low,
                )
            }
        }
    )
}

/**
 * One title's backdrop drawn live (Android 12 and later: its art's soft focus is a GPU blur), decoded at the size this
 * device makes backdrops, loaded as soon as it is asked for and drawn once it is [BackdropFade.shown] or coming in: its
 * picture, or the page colour wherever there is none to draw (no address, still loading, or failed), told while
 * drawing.
 */
@Composable
private fun LivePicture(art: BackdropArt, fade: BackdropFade, width: Dp, height: Dp) {
    val url = art.url
    val painter = url?.let { rememberBackdropArt(it, width, height) }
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
    if (painter == null) {
        Spacer(orPage)
    } else {
        HeroArt(painter, ArtShades.TvSoft, orPage, TvHomeLook.alignment, alpha)
    }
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
