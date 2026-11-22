package codes.afk.velvet.core.playback

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.ContentFrame
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW

/**
 * Draws the video of [controller], letterboxed to keep its shape, over black until the first frame. Only the video:
 * controls and subtitles are the screen's to draw over it ([PlayerController.cues]).
 *
 * The surface is a `SurfaceView`, which is what HDR, Dolby Vision and frame-rate matching need. A controller that is
 * not Velvet's engine (a test fake) has nothing to show, so this draws black.
 */
@OptIn(UnstableApi::class)
@Composable
public fun PlayerSurface(controller: PlayerController, modifier: Modifier = Modifier) {
    val player = (controller as? ExoPlayerController)?.mediaPlayer
    if (player == null) {
        Box(modifier.background(Color.Black))
        return
    }
    ContentFrame(
        player = player,
        modifier = modifier.background(Color.Black),
        surfaceType = SURFACE_TYPE_SURFACE_VIEW,
        contentScale = ContentScale.Fit,
        shutter = { Box(Modifier.fillMaxSize().background(Color.Black)) },
    )
}
