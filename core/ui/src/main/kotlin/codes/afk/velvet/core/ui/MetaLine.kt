package codes.afk.velvet.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

private val IMDbPadding = 3.dp
private val KeyPadding = 5.dp

/**
 * The line under a title: an IMDb chip with the [rating] when there is one, then the [facts] (year, runtime, genres)
 * with a faint dot between them. The line is body text on artwork; keep a fog behind it.
 */
@Composable
public fun MetaLine(rating: String?, facts: ImmutableList<String>, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rating != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.background(VelvetColors.fg, VelvetShapes.badge).padding(horizontal = IMDbPadding)) {
                    BasicText("IMDb", style = typography.label.copy(color = VelvetColors.ground))
                }
                BasicText(rating, style = typography.dataLarge)
            }
        }
        facts.forEachIndexed { index, fact ->
            if (index > 0 || rating != null) BasicText("·", style = typography.body.copy(color = VelvetColors.fg4))
            BasicText(fact, style = typography.body)
        }
    }
}

/**
 * A remote's key and what it does, for the TV's focused hero: "OK Resume", "Hold OK Episodes and info". The key is an
 * outlined cap, not a button: it takes no focus.
 */
@Composable
public fun KeyHint(key: String, action: String, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    val shadow = Shadow(color = VelvetColors.ground.copy(alpha = 0.55f), blurRadius = 16f)
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            key,
            modifier =
                Modifier.border(1.dp, VelvetColors.fg3, VelvetShapes.badge)
                    .padding(horizontal = KeyPadding + VelvetSpacing.xs, vertical = KeyPadding),
            style = typography.label.copy(color = VelvetColors.fg2),
        )
        BasicText(action, style = typography.body.copy(color = VelvetColors.fg3, shadow = shadow))
    }
}
