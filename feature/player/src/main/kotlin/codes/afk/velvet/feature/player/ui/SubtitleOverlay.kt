package codes.afk.velvet.feature.player.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.core.ui.Subtitles
import codes.afk.velvet.core.ui.videoFrame
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.subtitleLinesOf
import kotlin.math.roundToInt

/**
 * The subtitles of the video, drawn by Velvet instead of the player: text by the one subtitle renderer ([Subtitles],
 * the same that draws the style page's preview) in the viewer's [style], and pictures (PGS, VobSub) where their file
 * puts them. While the controls are up the text keeps [clearance] above the foot, if the viewer wants it kept clear of
 * them, easing up and back down. [scale] draws the text smaller as a whole: the picture-in-picture window. [endCover]
 * is how much of the screen's end a menu's panel covers (read while laying out): the text keeps to the film beside it.
 */
@Composable
internal fun SubtitleOverlay(
    live: PlayerLive,
    style: SubtitleStyle,
    formFactor: FormFactor,
    clearance: Dp,
    modifier: Modifier = Modifier,
    scale: Float = 1f,
    endCover: () -> Dp = NoCover,
) {
    val cues by live.cues.collectAsStateWithLifecycle()
    val lifted =
        animateDpAsState(
            if (style.keepClearOfControls) clearance else 0.dp,
            tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
            label = "clearance",
        )
    val lines = remember(cues) { subtitleLinesOf(cues.cues) }
    Box(modifier.fillMaxSize()) {
        PictureCues(cues)
        Subtitles(
            lines,
            style,
            formFactor,
            scale = scale,
            clearance = { lifted.value },
            frameAspect = cues.videoAspectRatio,
            endCover = endCover,
        )
    }
}

private val NoCover: () -> Dp = { 0.dp }

/** A subtitle picture and where it goes, as fractions of the video frame. */
private class Placed(val image: ImageBitmap, val cue: SubtitleCue.Image)

@Composable
private fun PictureCues(cues: SubtitleCues) {
    val pictures =
        remember(cues) { cues.cues.filterIsInstance<SubtitleCue.Image>().map { Placed(it.bitmap.asImageBitmap(), it) } }
    if (pictures.isEmpty()) return
    val aspect = cues.videoAspectRatio
    Canvas(Modifier.fillMaxSize()) {
        // The video is letterboxed inside the screen: the file's fractions are of the picture, not of the screen.
        val frame = videoFrame(IntSize(size.width.roundToInt(), size.height.roundToInt()), aspect)
        pictures.forEach { picture ->
            val cue = picture.cue
            drawImage(
                picture.image,
                dstOffset =
                    IntOffset(
                        (frame.left + cue.left * frame.width).roundToInt(),
                        (frame.top + cue.top * frame.height).roundToInt(),
                    ),
                dstSize = IntSize((cue.width * frame.width).roundToInt(), (cue.height * frame.height).roundToInt()),
            )
        }
    }
}
