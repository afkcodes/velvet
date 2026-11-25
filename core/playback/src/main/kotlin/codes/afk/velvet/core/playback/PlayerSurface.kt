package codes.afk.velvet.core.playback

import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import codes.afk.velvet.core.model.PictureFit
import kotlinx.coroutines.flow.map

/**
 * Draws the video of [controller] as [fit] lays it on the screen (by default whole, letterboxed to keep its shape),
 * over black until the first frame. Only the video: controls and subtitles are the screen's to draw over it
 * ([PlayerController.cues]).
 *
 * The surface is a `SurfaceView`, which is what HDR, Dolby Vision and frame-rate matching need. With [frames] the
 * surface is Velvet's own, so its picture can be copied for the glass over it (see [VideoFrames]); without, it is
 * Media3's `ContentFrame`. A controller that is not Velvet's engine (a test fake) has nothing to show, so this draws
 * black. The engine is told its frame's size and the fit, so its stats can say how large the picture is drawn.
 */
@OptIn(UnstableApi::class)
@Composable
public fun PlayerSurface(
    controller: PlayerController,
    modifier: Modifier = Modifier,
    fit: PictureFit = PictureFit.Fit,
    frames: VideoFrames? = null,
) {
    val engine = controller as? ExoPlayerController
    val player = engine?.mediaPlayer
    val window = LocalWindowInfo.current
    when {
        player == null -> Box(modifier.background(Color.Black))
        frames != null -> SampledSurface(player, controller, fit, frames, modifier.laidOutFor(engine, window))
        else ->
            ContentFrame(
                player = player,
                modifier = modifier.laidOutFor(engine, window).background(Color.Black),
                surfaceType = SURFACE_TYPE_SURFACE_VIEW,
                contentScale = fit.contentScale(),
                shutter = { Box(Modifier.fillMaxSize().background(Color.Black)) },
            )
    }
    if (engine != null) SideEffect { engine.pictureLayout.fit = fit }
}

/** Tells [engine] the size of the frame the picture is laid out in, and of [window], as they change. */
private fun Modifier.laidOutFor(engine: ExoPlayerController, window: WindowInfo): Modifier = onSizeChanged {
    engine.pictureLayout.frame = it
    engine.pictureLayout.window = window.containerSize
}

/**
 * What `ContentFrame` does (the picture laid out by its own size and [fit], black until the first frame), over a
 * `SurfaceView` this module holds, so [frames] can copy its picture while it is wanted.
 */
@OptIn(UnstableApi::class)
@Composable
private fun SampledSurface(
    player: Player,
    controller: PlayerController,
    fit: PictureFit,
    frames: VideoFrames,
    modifier: Modifier = Modifier,
) {
    val presentation = rememberPresentationState(player)
    var view by remember { mutableStateOf<SurfaceView?>(null) }
    Box(modifier.background(Color.Black)) {
        AndroidView(
            factory = { context -> SurfaceView(context).also { view = it } },
            modifier =
                Modifier.resizeWithContentScale(fit.contentScale(), presentation.videoSizeDp).onPlaced {
                    frames.area = it.boundsInParent()
                },
        )
        if (presentation.coverSurface) Box(Modifier.fillMaxSize().background(Color.Black))
    }
    val surface = view ?: return
    DisposableEffect(player, surface) {
        player.setVideoSurfaceView(surface)
        onDispose { player.clearVideoSurfaceView(surface) }
    }
    val playing = remember(controller) { controller.state.map { it.status == PlaybackStatus.Playing } }
    FrameSampling(surface, frames, playing)
}
