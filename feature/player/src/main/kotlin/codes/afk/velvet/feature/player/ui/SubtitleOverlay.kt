package codes.afk.velvet.feature.player.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.feature.player.PlayerLive
import kotlin.math.min
import kotlin.math.roundToInt

private val Backing = Color.Black.copy(alpha = 0.62f)
private val SideMargin = 48.dp
private val RestingBottom = 28.dp
private val TvTextSize = 22.sp
private val PhoneTextSize = 18.sp
private const val LINE_HEIGHT = 1.3f

/** Subtitles are set larger than the interface's body text: they are read at a glance, from the couch on TV. */
private fun textStyle(formFactor: FormFactor, base: TextStyle): TextStyle {
    val size = if (formFactor == FormFactor.Tv) TvTextSize else PhoneTextSize
    return base.copy(
        color = VelvetColors.fg,
        fontSize = size,
        fontWeight = FontWeight.Medium,
        lineHeight = size * LINE_HEIGHT,
        textAlign = TextAlign.Center,
    )
}

/**
 * The subtitles of the video, drawn by Velvet instead of the player: text in Mona Sans on a soft dark backing at the
 * bottom of the picture, and pictures (PGS, VobSub) where their file puts them. [lift] raises text above the controls
 * while they are shown, and eases back down. Style settings (size, colour, position) arrive in phase 3.
 */
@Composable
internal fun SubtitleOverlay(live: PlayerLive, formFactor: FormFactor, lift: Dp, modifier: Modifier = Modifier) {
    val cues by live.cues.collectAsStateWithLifecycle()
    val raised =
        animateDpAsState(lift, tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing), label = "lift")
    Box(modifier.fillMaxSize()) {
        PictureCues(cues)
        TextCues(cues, formFactor) { raised.value }
    }
}

@Composable
private fun BoxScope.TextCues(cues: SubtitleCues, formFactor: FormFactor, lift: () -> Dp) {
    val texts = cues.cues.filterIsInstance<SubtitleCue.Text>()
    if (texts.isEmpty()) return
    val style = textStyle(formFactor, VelvetTheme.typography.body)
    Column(
        Modifier.fillMaxWidth()
            .padding(horizontal = SideMargin)
            .padding(bottom = RestingBottom)
            .offset { IntOffset(0, -lift().roundToPx()) }
            .align(Alignment.BottomCenter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        texts.forEach { cue ->
            BasicText(
                text = remember(cue) { annotated(cue) },
                modifier =
                    Modifier.background(Backing, VelvetShapes.badge).padding(horizontal = 10.dp, vertical = 4.dp),
                style = style,
            )
        }
    }
}

private fun annotated(cue: SubtitleCue.Text): AnnotatedString = buildAnnotatedString {
    cue.runs.forEach { run ->
        val span =
            SpanStyle(
                fontWeight = if (run.bold) FontWeight.Bold else null,
                fontStyle = if (run.italic) FontStyle.Italic else null,
            )
        withStyle(span) { append(run.text) }
    }
}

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
        val ratio = aspect ?: (size.width / size.height)
        val frameWidth = min(size.width, size.height * ratio)
        val frameHeight = frameWidth / ratio
        val originX = (size.width - frameWidth) / 2f
        val originY = (size.height - frameHeight) / 2f
        pictures.forEach { picture ->
            val cue = picture.cue
            drawImage(
                picture.image,
                dstOffset =
                    IntOffset(
                        (originX + cue.left * frameWidth).roundToInt(),
                        (originY + cue.top * frameHeight).roundToInt(),
                    ),
                dstSize = IntSize((cue.width * frameWidth).roundToInt(), (cue.height * frameHeight).roundToInt()),
            )
        }
    }
}
