package codes.afk.velvet.core.designsystem.component

import android.graphics.Picture
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextPainter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints

/**
 * Words laid out and drawn once, off the main thread, into a picture ([TextPreparer.prepare]): a frame that shows them
 * only draws that picture. A television's CPU is slow at words it has not seen (the 2018 Sony spends some 30 ms
 * measuring a hero's eyebrow, facts and two lines of plot, and 15 more drawing them), which in one frame is a stutter;
 * laid out ahead, they cost the frame one op. [text] is what they say, for accessibility.
 */
@Immutable
public class PreparedText internal constructor(internal val picture: Picture, public val text: AnnotatedString)

/**
 * Lays out and records words exactly as a `BasicText` lays them out and draws them, in this screen's fonts, density and
 * direction ([rememberTextPreparer]). [prepare] may be called off the main thread, and should be.
 */
@Stable
public class TextPreparer internal constructor(private val measurer: TextMeasurer) {
    /**
     * [text] in [style] and [color], cut short with an ellipsis after [maxLines] lines, in a box at most [width] pixels
     * wide and [height] tall: what a `BasicText` in that box would draw at its top left, clipped as it clips.
     */
    public fun prepare(
        text: AnnotatedString,
        style: TextStyle,
        color: Color,
        width: Int,
        height: Int,
        maxLines: Int = 1,
    ): PreparedText {
        val layout =
            measurer.measure(
                text,
                style.copy(color = color),
                overflow = TextOverflow.Ellipsis,
                maxLines = maxLines,
                constraints = Constraints(maxWidth = width, minHeight = height, maxHeight = height),
            )
        val picture = Picture()
        val canvas = Canvas(picture.beginRecording(layout.size.width, layout.size.height))
        TextPainter.paint(canvas, layout)
        picture.endRecording()
        return PreparedText(picture, text)
    }
}

/** A [TextPreparer] for this screen's fonts, languages, density and direction, as its `BasicText`s have them. */
@Composable
public fun rememberTextPreparer(): TextPreparer {
    val fonts = LocalFontFamilyResolver.current
    val locales = LocalLocaleList.current
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    // No cache: each text is laid out once, where it is prepared.
    return remember(fonts, locales, density, direction) {
        TextPreparer(TextMeasurer(fonts, locales, density, direction, cacheSize = 0))
    }
}

/** Draws [words] at the top left of this box, as a `BasicText` there would, and tells accessibility what they say. */
public fun Modifier.prepared(words: PreparedText): Modifier = semantics {
    text = words.text
}
    .drawBehind { drawIntoCanvas { it.nativeCanvas.drawPicture(words.picture) } }
