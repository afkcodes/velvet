package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/**
 * A quality badge ("4K", "Dolby Vision", "Atmos", "CC"), written as the release names it: 19 dp tall, 10.5 bold at
 * secondary strength inside a 1 dp line of Bone at 36 %, radius 4. Shown only for what the title's releases really
 * have.
 */
@Composable
public fun QualityBadge(text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier = modifier.border(1.dp, VelvetColors.badgeLine, VelvetShapes.badge).padding(horizontal = 6.dp),
        style = VelvetTheme.typography.badge,
        maxLines = 1,
    )
}

/**
 * A fact chip of a release (1080p, HEVC, Atmos): 11 sp, 600, white 10 %. The one that decides the choice is [decisive]
 * and inverted: white with page-coloured text.
 */
@Composable
public fun FactChip(text: String, modifier: Modifier = Modifier, decisive: Boolean = false) {
    val style = VelvetTheme.typography.chip
    BasicText(
        text,
        modifier =
            modifier
                .background(if (decisive) VelvetColors.action else VelvetColors.pill, VelvetShapes.chip)
                .padding(horizontal = 7.dp, vertical = 3.dp),
        style = if (decisive) style.copy(color = VelvetColors.onAction) else style,
    )
}
