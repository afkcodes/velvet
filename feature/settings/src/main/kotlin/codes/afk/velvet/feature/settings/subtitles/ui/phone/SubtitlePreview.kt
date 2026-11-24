package codes.afk.velvet.feature.settings.subtitles.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import codes.afk.velvet.core.ui.SubtitleLine
import codes.afk.velvet.core.ui.Subtitles
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.core.ui.subtitleBaseSize
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.subtitles.PreviewFrame
import kotlinx.collections.immutable.persistentListOf

// `.preview`: 18 under the title, 16 in from each side, 196 tall, radius 16, a .5 dp rim of white 12 % inside its edge;
// the frame at brightness .8 (black at 20 % over it).
private val PreviewTop = 18.dp
private val PreviewHeight = 196.dp
private val PreviewShape = RoundedCornerShape(16.dp)
private val PreviewRim = .5.dp
private val PreviewRimColor = Color.White.copy(alpha = .12f)
private val FrameDim = Color.Black.copy(alpha = .2f)

/**
 * The preview draws the player's subtitles to this scale, so its Large is the mock's 19 on its 196 dp frame: every
 * choice keeps its place against the others, and the frame shows them as the film will.
 */
private val PreviewScale = 19.sp.value / (subtitleBaseSize(FormFactor.Phone).value * SubtitleSize.Large.scale)

/**
 * The live preview (`.preview`): [frame], the title watched last or Velvet's neutral one, and two lines over it drawn
 * by [Subtitles], the player's own renderer, in [style].
 */
@Composable
internal fun SubtitlePreview(frame: PreviewFrame, style: SubtitleStyle, modifier: Modifier = Modifier) {
    val sample = stringResource(R.string.subtitle_style_sample)
    val lines = remember(sample) { persistentListOf(SubtitleLine(AnnotatedString(sample))) }
    Box(
        modifier
            .padding(start = Gutter, end = Gutter, top = PreviewTop)
            .fillMaxWidth()
            .height(PreviewHeight)
            .clip(PreviewShape)
            .background(VelvetColors.card)
            .testTag("subtitle-style:preview")
    ) {
        FramePicture(frame)
        Subtitles(lines, style, FormFactor.Phone, scale = PreviewScale)
        Box(Modifier.fillMaxSize().border(PreviewRim, PreviewRimColor, PreviewShape))
    }
}

/** The frame under the lines, dimmed a little as the mock's `brightness(.8)` does; nothing while it is being found. */
@Composable
private fun FramePicture(frame: PreviewFrame) {
    val dimmed =
        Modifier.fillMaxSize().drawWithContent {
            drawContent()
            drawRect(FrameDim)
        }
    when (frame) {
        PreviewFrame.Finding -> Unit
        is PreviewFrame.Art -> {
            val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } - Gutter * 2
            Image(
                rememberArtwork(frame.url, width, PreviewHeight, arrives = true),
                contentDescription = null,
                modifier = dimmed,
                contentScale = ContentScale.Crop,
            )
        }
        PreviewFrame.Neutral ->
            Image(
                painterResource(R.drawable.subtitle_preview_frame),
                contentDescription = null,
                modifier = dimmed,
                contentScale = ContentScale.Crop,
            )
    }
}
