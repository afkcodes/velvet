package codes.afk.velvet.feature.detail.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.TitleUi

// `.sep`: a 3 dp dot at 60 % of the words' ink, 7 to either side; the star 14, 4 before the rating.
private val DotSize = 3.dp
private val DotSide = 7.dp
private const val DOT_INK = .6f
private val Star = 14.dp
private val StarGap = 4.dp

/**
 * A title's facts over its picture (`.ts-meta`, `.pt-meta`): the solid star and the rating in [star]'s ink, then the
 * year, the length or seasons and the genre, a small dot between each, all in [ink]. They wrap where they must, at a
 * dot.
 */
@Composable
internal fun TitleFacts(title: TitleUi, ink: Color, star: Color, modifier: Modifier = Modifier) {
    val style = VelvetTheme.type.meta
    FlowRow(modifier, itemVerticalAlignment = Alignment.CenterVertically) {
        title.rating?.let { rating ->
            Row(horizontalArrangement = Arrangement.spacedBy(StarGap), verticalAlignment = Alignment.CenterVertically) {
                VelvetIcon(VelvetGlyph.Star, null, Modifier.size(Star), tint = star)
                BasicText(rating, style = style, color = { ink }, maxLines = 1)
            }
        }
        title.facts.forEachIndexed { index, fact ->
            if (index > 0 || title.rating != null) Dot(ink)
            BasicText(fact, style = style, color = { ink }, maxLines = 1)
        }
    }
}

@Composable
private fun Dot(ink: Color) {
    Spacer(
        Modifier.padding(horizontal = DotSide).size(DotSize).drawBehind {
            drawCircle(ink, alpha = DOT_INK)
        }
    )
}
