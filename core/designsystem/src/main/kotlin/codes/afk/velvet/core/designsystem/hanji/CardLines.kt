package codes.afk.velvet.core.designsystem.hanji

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

// `.tv-card .vv-prog`, `.cw .vv-prog`: 10 under the art; `.name`, `.t`: 9 under what is above them.
private val ProgressTop = 10.dp
private val TitleTop = 9.dp
private const val LEAD_SEPARATOR = " · "

/**
 * What stands under a card's art, as the Home mocks set it: an optional [progress] bar (0 to 1, 10 dp under the art),
 * the [title] 9 dp under what is above it in [titleStyle] and the ink, and an optional [line] [lineTop] under the
 * title in Hanji's sub, dim ("38 min left", "2026 · Documentary"), with an optional [lead] before it in the ink
 * ("S1 · E4", the phone's `.s b`). Each is one line, cut short with an ellipsis. The title is its own text in [titleInk]
 * (the ink unless said), read while drawing: a TV card's focus colours its name without composing it again.
 */
@Composable
public fun CardLines(
    title: String,
    line: String?,
    modifier: Modifier = Modifier,
    titleStyle: TextStyle = VelvetTheme.type.cardTitle,
    progress: Float? = null,
    lead: String? = null,
    lineTop: Dp = 0.dp,
    titleInk: ColorProducer? = null,
) {
    val colors = VelvetTheme.colors
    val words =
        remember(line, lead, colors) {
            if (lead == null) {
                line?.let { buildAnnotatedString { append(it) } }
            } else {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.fg, fontWeight = FontWeight.Medium)) { append(lead) }
                    if (!line.isNullOrEmpty()) append(LEAD_SEPARATOR + line)
                }
            }
        }
    Column(modifier) {
        if (progress != null) ProgressBar({ progress }, Modifier.padding(top = ProgressTop).fillMaxWidth())
        BasicText(
            title,
            Modifier.padding(top = TitleTop),
            style = titleStyle,
            color = titleInk ?: ColorProducer { colors.fg },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (words != null) {
            BasicText(
                words,
                Modifier.padding(top = lineTop),
                style = VelvetTheme.type.sub,
                color = { colors.fgDim },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
