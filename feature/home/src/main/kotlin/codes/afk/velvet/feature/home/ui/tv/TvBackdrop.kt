package codes.afk.velvet.feature.home.ui.tv

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ShadeStop
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.ui.BackdropBaker
import codes.afk.velvet.core.ui.BackdropLook
import codes.afk.velvet.core.ui.rememberBackdropPixels
import codes.afk.velvet.core.ui.rememberBakedBackdrop
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A picture that waits to come in makes the one coming in before it finish this fast (a button's focus change). */
private const val HURRY_MILLIS = VelvetMotion.FastMillis

// `.th-stage` and `.th .art` at 960 x 540: the stage is 440 tall (300 on the light paper, where it ends straight), the
// art 780 x 439 at its top right, cut at `object-position: 60% 30%`.
private val StageWidth = 960.dp
private val StageHeight = 440.dp
private val PaperStageHeight = 300.dp
private val ArtBox = DpRect(left = 180.dp, top = 0.dp, right = 960.dp, bottom = 439.dp)
private val ArtAlignment = BiasAlignment(horizontalBias = .2f, verticalBias = -.4f)
private val TopFade = 120.dp

// `.art::before`, `.art::after` and `.topfade`, as shares of their runs and the ground's (or black's) opacity.
private val LeftShade = listOf(ShadeStop(0f, 1f), ShadeStop(.18f, .82f), ShadeStop(.46f, .42f), ShadeStop(.72f, 0f))
private val FootShade = listOf(ShadeStop(0f, 1f), ShadeStop(.26f, .6f), ShadeStop(.56f, 0f))
private val PaperFootShade = listOf(ShadeStop(0f, 1f), ShadeStop(.22f, .7f), ShadeStop(.5f, 0f))
private val TopShade = listOf(ShadeStop(0f, .8f), ShadeStop(.52f, .66f), ShadeStop(1f, 0f))

/**
 * TV Home's stage as the mock draws it on [ground] (the stage's own colour): on a dark paper it is 440 dp tall and its
 * art fades into the page; on the light paper ([straight]) it is 300 dp tall and ends straight.
 */
internal fun homeStageLook(ground: Color, straight: Boolean): BackdropLook =
    BackdropLook(
        ground = ground,
        stage = DpSize(StageWidth, if (straight) PaperStageHeight else StageHeight),
        art = ArtBox,
        alignment = ArtAlignment,
        left = LeftShade,
        foot = if (straight) PaperFootShade else FootShade,
        footAt = if (straight) PaperStageHeight else ArtBox.bottom,
        footHeight = if (straight) PaperStageHeight else ArtBox.bottom,
        top = TopShade,
        topHeight = TopFade,
    )

/**
 * The stage of the TV's Home (`.th-stage`): the title's backdrop at the top right of the screen, under its shades into
 * the ground, and the top fade under the bar, baked with them into one opaque bitmap off the main thread
 * ([rememberBakedBackdrop]), so a frame paints the stage once. A new title's stage comes in over the old one once it is
 * baked ([BackdropFade]); with no [url], or a picture that cannot be had, the stage is its ground. Below it is the
 * window's own ground, which costs nothing.
 *
 * It is a layer of its own, so a fade redraws only it, and nothing else on Home redraws it: two pictures while one
 * comes in over the other, each straight onto the screen, never through a buffer of its own.
 */
@Composable
internal fun TvBackdrop(url: String?, look: BackdropLook, baker: BackdropBaker, modifier: Modifier = Modifier) {
    val fade = remember { BackdropFade(url) }
    val wanted = rememberUpdatedState(url)
    LaunchedEffect(fade) { fade.follow { wanted.value } }
    Box(modifier.fillMaxWidth().height(look.stage.height).graphicsLayer()) {
        val pixels = rememberBackdropPixels(look.stage.width, look.stage.height)
        for (art in listOfNotNull(fade.shown, fade.coming, BackdropArt(url)).distinct()) {
            key(art) { BakedPicture(art, fade, pixels, look, baker) }
        }
    }
}

/**
 * One title's stage baked ([rememberBakedBackdrop]) at the size this device makes backdrops ([pixels]), drawn scaled to
 * the stage once it is [BackdropFade.shown] or coming in, or the stage's ground where there is no picture.
 */
@Composable
private fun BakedPicture(
    art: BackdropArt,
    fade: BackdropFade,
    pixels: IntSize,
    look: BackdropLook,
    baker: BackdropBaker,
) {
    val url = art.url
    val backdrop = url?.let { rememberBakedBackdrop(it, pixels, look, baker.context) }
    if (url != null && backdrop?.value != null) {
        DisposableEffect(fade, url) {
            fade.settled += url
            onDispose { fade.settled -= url }
        }
    }
    if (art != fade.shown && art != fade.coming) return
    val alpha = { fade.alphaOf(art) }
    val ground = look.ground
    Spacer(
        Modifier.fillMaxSize().drawBehind {
            val picture = backdrop?.value?.picture
            if (picture == null) {
                drawRect(ground, alpha = alpha())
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

/** What fills the stage for a title: the picture at [url], or the ground when it is null. */
@Immutable internal data class BackdropArt(val url: String?)

/**
 * Which stages are drawn as the title changes: the one [shown] whole and, while a fade is under way, the one [coming]
 * in over it, rising from clear to opaque over [VelvetMotion.ArtMillis]. When the fade ends, the new one is shown and
 * the old one goes.
 *
 * A title's stage comes in once it is baked or its picture failed ([settled]), so a slow picture never fades in as
 * nothing. One asked for while another is coming in waits for it, and has it finish quickly ([HURRY_MILLIS]), so
 * browsing fast never draws more than two stages: the cost stays bounded however fast the remote is pressed. The first
 * picture is simply there.
 */
@Stable
internal class BackdropFade(initial: String?) {
    var shown: BackdropArt by mutableStateOf(BackdropArt(initial))
        private set

    var coming: BackdropArt? by mutableStateOf(null)
        private set

    /** The pictures that are baked or failed: those ready to come in. Kept by the pictures themselves. */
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

    /** [url]'s stage, if it is not the one on screen (or coming in) and is ready to come in. */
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
