package codes.afk.velvet.core.playback

import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberPresentationState
import codes.afk.velvet.core.model.PictureFit
import kotlinx.coroutines.flow.map

/**
 * Draws the video of [controller] as [fit] lays it on the screen (by default whole, keeping its shape), over black
 * until the first frame. Only the video: controls and subtitles are the screen's to draw over it
 * ([PlayerController.cues]).
 *
 * In Fit, a film encoded with bars in its frame is drawn so that its picture ([PlayerController.pictureArea]) is what
 * fits the screen whole: just large enough that the bars go past the screen's edges and the picture never does, easing
 * there on [pictureMotion] once the area is known. A frame with no bars, or whose picture is as wide as the screen
 * already, is drawn as it is. The other fits lay out the whole frame. While [zoom] holds the picture between Fit and
 * Fill (a pinch), it is laid out there, the surface itself at each size in between, as Fill lays it out.
 *
 * The surface is a `SurfaceView`, which is what HDR, Dolby Vision and frame-rate matching need, and Velvet's own, so
 * its picture can be sampled for its bars and, with [frames], copied for the glass over it (see [VideoFrames]). A
 * controller that is not Velvet's engine (a test fake) has nothing to show, so this draws black. The engine is told its
 * frame's size and the fit, so its stats can say how large the picture is drawn.
 */
@Composable
public fun PlayerSurface(
    controller: PlayerController,
    modifier: Modifier = Modifier,
    fit: PictureFit = PictureFit.Fit,
    frames: VideoFrames? = null,
    pictureMotion: AnimationSpec<Float> = snap(),
    zoom: PictureZoom? = null,
) {
    val engine = controller as? ExoPlayerController
    val window = LocalWindowInfo.current
    when (engine) {
        null -> Box(modifier.background(Color.Black))
        else -> VideoSurface(engine, fit, frames, pictureMotion, zoom, modifier.laidOutFor(engine, window))
    }
    if (engine != null) SideEffect { engine.pictureLayout.fit = fit }
}

/** Tells [engine] the size of the box the picture is laid out in, and of [window], as they change. */
private fun Modifier.laidOutFor(engine: ExoPlayerController, window: WindowInfo): Modifier = onSizeChanged {
    engine.pictureLayout.frame = it
    engine.pictureLayout.window = window.containerSize
}

/**
 * The video on a `SurfaceView` this module holds, laid out by [fit] and its picture's part of the frame, black until
 * the first frame. While it shows, the engine samples its frames for bars; with [frames], they are copied for the glass
 * too, while wanted.
 */
@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    engine: ExoPlayerController,
    fit: PictureFit,
    frames: VideoFrames?,
    motion: AnimationSpec<Float>,
    zoom: PictureZoom?,
    modifier: Modifier = Modifier,
) {
    val player = engine.mediaPlayer
    val presentation = rememberPresentationState(player)
    val area by engine.pictureArea.collectAsState()
    val frame = presentation.videoSizeDp?.toPixels(LocalDensity.current) ?: Size.Zero
    val placement = rememberFramePlacement(frame, area, fit, motion, zoom)

    var view by remember { mutableStateOf<SurfaceView?>(null) }
    Box(modifier.background(Color.Black)) {
        AndroidView(
            factory = { context -> SurfaceView(context).also { view = it } },
            modifier = Modifier.fillMaxSize().placedAs(placement),
        )
        if (presentation.coverSurface) Box(Modifier.fillMaxSize().background(Color.Black))
    }
    val surface = view ?: return
    DisposableEffect(player, surface) {
        player.setVideoSurfaceView(surface)
        engine.pictureWatch.source = SurfaceSampler(surface)
        onDispose {
            engine.pictureWatch.source = null
            player.clearVideoSurfaceView(surface)
        }
    }
    if (frames == null) return
    SideEffect { frames.placement = placement }
    val playing = remember(engine) { engine.state.map { it.status == PlaybackStatus.Playing } }
    FrameSampling(surface, frames, playing)
}

/** A size in dp (the presentation state's) in this screen's pixels. */
private fun Size.toPixels(density: Density) = Size(width * density.density, height * density.density)
