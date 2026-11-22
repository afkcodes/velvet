package codes.afk.velvet.core.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

private const val SEPARATOR_ALPHA = 0.5f

/**
 * The line under a title ("2024 · 2 h 46 min · Sci-fi · IMDb 8.5"): the [facts] in secondary text with a dot at half
 * strength between them. It wraps when it must. The line is text on artwork: keep it where the shade is darkest.
 */
@Composable
public fun FactsLine(facts: ImmutableList<String>, modifier: Modifier = Modifier) {
    val style = VelvetTheme.typography.facts
    val text =
        remember(facts, style) {
            buildAnnotatedString {
                facts.forEachIndexed { index, fact ->
                    if (index > 0)
                        withStyle(SpanStyle(color = style.color.copy(alpha = SEPARATOR_ALPHA))) { append(" · ") }
                    append(fact)
                }
            }
        }
    BasicText(text, modifier, style = style)
}
