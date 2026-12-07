package codes.afk.velvet.feature.detail.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.R

/** Room kept at the end of the last line for "… More", in characters beyond the word itself. */
private const val ROOM = 4
private const val UNCUT = -1

/**
 * A story clamped to [lines] lines (`.pt-story`), dim, with "… More" in the ink at the end of the last when it says
 * more; a tap reads it whole, and another folds it again ("Less"). Where it is cut is found once, as it is first laid
 * out, so the story is laid out twice at most.
 */
@Composable
internal fun Story(text: String, lines: Int, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    var open by rememberSaveable { mutableStateOf(false) }
    var cut by remember(text) { mutableIntStateOf(UNCUT) }
    val more = stringResource(R.string.detail_read_more)
    val less = stringResource(R.string.detail_read_less)
    val words =
        remember(text, cut, open, more, less, colors) {
            val strong = SpanStyle(color = colors.fg, fontWeight = FontWeight.SemiBold)
            when {
                cut == UNCUT -> AnnotatedString(text)
                open ->
                    buildAnnotatedString {
                        append(text)
                        append(' ')
                        withStyle(strong) { append(less) }
                    }
                else ->
                    buildAnnotatedString {
                        append(text.take(cut).trimEnd())
                        append("… ")
                        withStyle(strong) { append(more) }
                    }
            }
        }
    BasicText(
        words,
        modifier.then(if (cut != UNCUT) Modifier.pressable({ open = !open }).testTag("btn:read") else Modifier),
        style = VelvetTheme.type.story,
        color = { colors.fgDim },
        maxLines = if (open) Int.MAX_VALUE else lines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (cut == UNCUT && !open && it.hasVisualOverflow) cut = cutOf(it, lines, more.length) },
    )
}

/** Where to end the story so "… More" fits at the end of its last line: that line's end, less the room it takes. */
private fun cutOf(layout: TextLayoutResult, lines: Int, word: Int): Int {
    val last = (lines - 1).coerceAtMost(layout.lineCount - 1)
    return (layout.getLineEnd(last, visibleEnd = true) - word - ROOM).coerceAtLeast(0)
}
