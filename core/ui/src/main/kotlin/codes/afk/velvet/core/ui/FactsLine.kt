package codes.afk.velvet.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

// `.sep`: a dot of 3, the words' own ink at 60 %, 7 to each side, a pixel above the middle of the line.
private val Dot = 3.dp
private val DotSide = 7.dp
private val DotRise = (-1).dp
private const val DOT_ALPHA = 0.6f

/**
 * The line under a title ("2026 • 2 h 55 min • Documentary, Biography • IMDb 7.9"): the [facts] in [style] and
 * [color], a small round dot of the same ink between them. One line: the last fact is cut short if it must be.
 */
@Composable
public fun FactsLine(
    facts: ImmutableList<String>,
    modifier: Modifier = Modifier,
    style: TextStyle = VelvetTheme.type.meta,
    color: Color = VelvetTheme.colors.fgDim,
) {
    val dot = color.copy(alpha = color.alpha * DOT_ALPHA)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        facts.forEachIndexed { index, fact ->
            if (index > 0) {
                Spacer(
                    Modifier.padding(horizontal = DotSide).offset(y = DotRise).size(Dot).drawBehind {
                        drawCircle(dot)
                    }
                )
            }
            BasicText(fact, style = style, color = { color }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
