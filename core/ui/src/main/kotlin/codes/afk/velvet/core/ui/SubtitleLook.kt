package codes.afk.velvet.core.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.core.model.SubtitleStyle
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One subtitle to draw: its words with their emphasis and, where the file styles its own text (ASS/SSA), their colours
 * and the file's [look]. Without a look it is drawn in the viewer's style, at the foot of the screen.
 */
@Immutable public class SubtitleLine(public val text: AnnotatedString, public val look: FileLook? = null)

/**
 * Where and how a file that styles its own text (ASS/SSA) sets a line: the point [xAnchor] of the way across it (0 its
 * start, .5 its middle, 1 its end) stands [x] across the video frame, and the point [yAnchor] of the way down it stands
 * [y] down the frame (fractions); its lines are aligned on [xAnchor]. Its letters are [textHeight] of the frame's
 * height (null: the viewer's size), and [box] is the box the file draws behind it, if any.
 */
@Immutable
public class FileLook(
    public val x: Float,
    public val xAnchor: Float,
    public val y: Float,
    public val yAnchor: Float,
    public val textHeight: Float?,
    public val box: Color?,
)

/** The size subtitles are drawn at in the Small style, before the viewer's size: today's size on each screen. */
public fun subtitleBaseSize(formFactor: FormFactor): TextUnit = if (formFactor == FormFactor.Tv) 22.sp else 18.sp

/** The colour of the viewer's choice. */
public val SubtitleColor.ink: Color
    get() =
        when (this) {
            SubtitleColor.White -> VelvetColors.subtitleWhite
            SubtitleColor.WarmWhite -> VelvetColors.subtitleWarmWhite
            SubtitleColor.Yellow -> VelvetColors.subtitleYellow
            SubtitleColor.Cyan -> VelvetColors.subtitleCyan
            SubtitleColor.Green -> VelvetColors.subtitleGreen
        }

/** The box behind the words with the Box edge, as dark as the viewer chose. */
internal val SubtitleStyle.boxColor: Color
    get() = VelvetColors.subtitleEdge.copy(alpha = boxDarkness.percent / PERCENT)

/**
 * How far above the foot of the picture the text rests, before any scale: Standard is where it stood before there was a
 * choice (its words' foot 30 dp up); Low hugs the edge; Raised clears a burnt-in caption or a TV's overscan.
 */
internal val SubtitleHeight.restingBottom: Dp
    get() =
        when (this) {
            SubtitleHeight.Low -> 12.dp
            SubtitleHeight.Standard -> 30.dp
            SubtitleHeight.Raised -> 56.dp
        }

/** A file's own size against the viewer's: Large, the default, keeps it as the file sets it. */
internal val SubtitleSize.againstDefault: Float
    get() = scale / SubtitleSize.Large.scale

/**
 * The video's picture inside a [container] that shows it whole and centred at [aspect] (width over height), as the
 * player's Fit does; the whole container while the shape is unknown.
 */
public fun videoFrame(container: IntSize, aspect: Float?): Rect {
    val width = container.width.toFloat()
    val height = container.height.toFloat()
    val known = aspect?.takeIf { it > 0f }
    if (known == null || width <= 0f || height <= 0f) return Rect(0f, 0f, width, height)
    val frameWidth = min(width, height * known)
    val frameHeight = frameWidth / known
    val left = (width - frameWidth) / 2f
    val top = (height - frameHeight) / 2f
    return Rect(left, top, left + frameWidth, top + frameHeight)
}

/**
 * Where a line of [size] set by its file's [look] goes in [frame]: its anchor on the file's point, kept inside the
 * frame, and its foot no lower than [floor] (a y, in the container's pixels) when it stands in the lower half, so it
 * keeps clear of the controls as the viewer's own lines do.
 */
internal fun placeFileLine(look: FileLook, size: IntSize, frame: Rect, floor: Float): IntOffset {
    val left = (frame.left + look.x * frame.width - look.xAnchor * size.width)
    val top = (frame.top + look.y * frame.height - look.yAnchor * size.height)
    val lifted = if (look.y >= HALF && top + size.height > floor) floor - size.height else top
    val x = left.coerceIn(frame.left, (frame.right - size.width).coerceAtLeast(frame.left))
    val y = lifted.coerceIn(frame.top, (frame.bottom - size.height).coerceAtLeast(frame.top))
    return IntOffset(x.roundToInt(), y.roundToInt())
}

/** How wide a line anchored at [look]'s point may run before it wraps: to the frame's edge on its open side(s). */
internal fun fileLineWidth(look: FileLook, frameWidth: Float): Float {
    val room =
        when {
            look.xAnchor <= 0f -> 1f - look.x
            look.xAnchor >= 1f -> look.x
            else -> 2f * min(look.x, 1f - look.x)
        }
    return frameWidth * room.coerceIn(MIN_ROOM, 1f)
}

private const val PERCENT = 100f
private const val HALF = .5f

/** A line at the very edge of the frame still gets a tenth of it to wrap in. */
private const val MIN_ROOM = .1f
