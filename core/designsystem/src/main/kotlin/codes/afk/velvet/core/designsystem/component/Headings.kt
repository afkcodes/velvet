package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** A section title's line, 22/26 (the mock's `.sec h2`): the part of a section's height the heading is. */
public val SectionHeadingLine: Dp = 26.dp

/** The title of a page ("Library"): 34 sp on the phone (28 on TV), 600, tight. [modifier] sets the page's gutter. */
@Composable
public fun PageTitle(text: String, modifier: Modifier = Modifier) {
    BasicText(text, modifier = modifier, style = VelvetTheme.typography.pageTitle)
}

/**
 * A section's heading with, on the phone, "See all ›" at the right when [onSeeAll] and [seeAllLabel] are given, on the
 * heading's baseline (14 medium, tertiary, a 14 dp arrow 2 dp after it). On TV pass no [onSeeAll]: a heading is not
 * focusable there. [modifier] sets the gutter.
 */
@Composable
public fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    seeAllLabel: String? = null,
    onSeeAll: (() -> Unit)? = null,
) {
    val typography = VelvetTheme.typography
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        BasicText(title, Modifier.alignByBaseline(), style = typography.sectionTitle)
        if (onSeeAll != null && seeAllLabel != null) {
            Row(
                Modifier.alignByBaseline().padding(start = 12.dp).pressable(onSeeAll),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(seeAllLabel, style = typography.seeAll)
                VelvetIcon(
                    VelvetGlyph.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = VelvetColors.fg3,
                )
            }
        }
    }
}
