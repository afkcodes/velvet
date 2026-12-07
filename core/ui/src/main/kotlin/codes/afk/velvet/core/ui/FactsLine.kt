package codes.afk.velvet.core.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/**
 * The mock's `.sep`: a small dot of the words' own ink at 60 %, 7 dp to each side. A middle dot is that dot, and an en
 * space at 14 sp is those 7 dp: one line of words, measured and drawn once.
 */
private const val SEPARATOR = " · "
private const val DOT_ALPHA = 0.6f

/**
 * The line under a title ("2026 · 2 h 55 min · Documentary, Biography · IMDb 7.9"): the [facts] in [style] and [color],
 * a small dot of the same ink between them. One line, one text: cut short at its end if it must be.
 */
@Composable
public fun FactsLine(
    facts: ImmutableList<String>,
    modifier: Modifier = Modifier,
    style: TextStyle = VelvetTheme.type.meta,
    color: Color = VelvetTheme.colors.fgDim,
) {
    val text = remember(facts, color) { factsText(facts, color) }
    BasicText(text, modifier, style = style, color = { color }, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** The words of a [FactsLine]: the [facts] with a small dot of [color] at 60 % between them. */
public fun factsText(facts: List<String>, color: Color): AnnotatedString {
    val dot = SpanStyle(color = color.copy(alpha = color.alpha * DOT_ALPHA))
    return buildAnnotatedString {
        facts.forEachIndexed { index, fact ->
            if (index > 0) withStyle(dot) { append(SEPARATOR) }
            append(fact)
        }
    }
}
