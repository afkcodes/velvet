package codes.afk.velvet.feature.player.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.core.playback.FittedFrame
import codes.afk.velvet.core.playback.PictureArea
import codes.afk.velvet.core.playback.PictureZoom
import codes.afk.velvet.core.playback.PlaybackProgress
import codes.afk.velvet.core.playback.SubtitleCue
import codes.afk.velvet.core.playback.SubtitleCues
import codes.afk.velvet.feature.player.PlayerLive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

private val FRAME_COLOURS = listOf(Color(0xFF1B3B4B), Color(0xFF2F5560), Color(0xFF0F1D26))

/** A sunlit frame: warm light, a peach glow and a pale sky, about as bright as a film gets. */
private val BRIGHT_FRAME_COLOURS = listOf(Color(0xFFFFF4D6), Color(0xFFFFD2B3), Color(0xFFBFE3F7))

/** A few lights in the made-up frame, so it reads as a picture with its bright and dark parts. */
private fun DrawScope.drawLamps() {
    Lamps.forEach { (x, y, radius) ->
        val centre = Offset(size.width * x, size.height * y)
        drawCircle(
            Brush.radialGradient(listOf(Lamp, Color.Transparent), centre, size.height * radius),
            radius = size.height * radius,
            center = centre,
        )
    }
}

private val Lamp = Color(0xFFE8F1F4).copy(alpha = .55f)
private val Lamps =
    listOf(Triple(.64f, .02f, .08f), Triple(.14f, .46f, .05f), Triple(.82f, .5f, .06f), Triple(.5f, .7f, .22f))

/**
 * A player with nothing behind it: a fixed position and a made-up frame where the video would be, with a few [lamps]
 * lit in it. With [bars] the frame is a 16:9 one with black bars around its picture, laid out as the player's surface
 * lays the video ([FittedFrame]), so Fit takes them off a screen of another shape. A [card] draws the mocks' test
 * frames (all white, colour bars) in place of the film.
 */
internal class PreviewLive(
    positionMs: Long = SAMPLE_POSITION_MS,
    bufferedMs: Long = SAMPLE_BUFFERED_MS,
    durationMs: Long = SAMPLE_DURATION_MS,
    cues: List<SubtitleCue> = emptyList(),
    private val lamps: Boolean = false,
    private val bars: PictureArea? = null,
    bright: Boolean = false,
    private val card: TestCard? = null,
) : PlayerLive {
    private val frame = if (bright) BRIGHT_FRAME_COLOURS else FRAME_COLOURS

    override val progress: StateFlow<PlaybackProgress> =
        MutableStateFlow(PlaybackProgress(positionMs, bufferedMs, durationMs))

    override val cues: StateFlow<SubtitleCues> = MutableStateFlow(SubtitleCues(cues, videoAspectRatio = SAMPLE_ASPECT))

    override val zoom = PictureZoom()

    @Composable
    override fun Video(fit: PictureFit, modifier: Modifier) {
        val picture = bars
        if (picture == null) {
            Box(modifier.drawBehind { drawFilm(frame, lamps, card) })
        } else {
            FittedFrame(SAMPLE_FRAME, picture, fit, modifier.background(Color.Black), zoom = zoom) {
                Spacer(
                    Modifier.fillMaxSize().testTag("preview:frame").drawBehind {
                        drawBarredFrame(picture, frame, lamps, card)
                    }
                )
            }
        }
    }

    private companion object {
        const val SAMPLE_ASPECT = 16f / 9f
        val SAMPLE_FRAME = Size(1920f, 1080f)
    }
}

/**
 * The mocks' test frames (`frame-white`, `frame-bars`): the brightest film there is, and every colour at its fullest.
 */
internal enum class TestCard {
    White,
    Bars,
}

/** The whole of a 16:9 frame as its picture: no bars in it, so the screen's own shape decides where it stands. */
internal val WholeFrame = PictureArea(0f, 0f, 1f, 1f)

/** The made-up film over [area] of this box: its colours and [lamps], or the [card] in its place. */
private fun DrawScope.drawFilm(colours: List<Color>, lamps: Boolean, card: TestCard?, area: Rect = size.toRect()) {
    when (card) {
        TestCard.White -> drawRect(Color.White, area.topLeft, area.size)
        TestCard.Bars -> drawColourBars(area)
        null -> {
            drawRect(Brush.linearGradient(colours, area.topLeft, area.bottomRight), area.topLeft, area.size)
            if (lamps) drawLamps()
        }
    }
}

/** The mock's colour bars over [area]: six across its top 68 %, four across the rest. */
private fun DrawScope.drawColourBars(area: Rect) {
    val split = area.top + area.height * BARS_TOP
    drawBars(TopBars, area.left, area.width, area.top, split)
    drawBars(FootBars, area.left, area.width, split, area.bottom)
}

private fun DrawScope.drawBars(colours: List<Color>, left: Float, width: Float, top: Float, bottom: Float) {
    val each = width / colours.size
    colours.forEachIndexed { index, colour ->
        drawRect(colour, Offset(left + each * index, top), Size(each, bottom - top))
    }
}

private const val BARS_TOP = .68f
private val TopBars = listOf(Color.Red, Color.Green, Color.Yellow, Color.Blue, Color.Magenta, Color.Cyan)
private val FootBars = listOf(Color.White, Color.Yellow, Color.Cyan, Color.Magenta)

/** A frame of black with its picture (the made-up film) inside [area], as a film with bars in its frame is encoded. */
private fun DrawScope.drawBarredFrame(area: PictureArea, colours: List<Color>, lamps: Boolean, card: TestCard?) {
    drawRect(Color.Black)
    val picture =
        Rect(size.width * area.left, size.height * area.top, size.width * area.right, size.height * area.bottom)
    clipRect(picture.left, picture.top, picture.right, picture.bottom) { drawFilm(colours, lamps, card, picture) }
}
