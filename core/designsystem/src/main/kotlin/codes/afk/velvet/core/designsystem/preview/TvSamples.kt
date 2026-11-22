package codes.afk.velvet.core.designsystem.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.focus.CardPivot
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCircleIconButton
import codes.afk.velvet.core.designsystem.tv.TvPillButton

/** The TV buttons: a primary with a detail, secondaries, and circle icon buttons. Tags are `button:<name>`. */
@Composable
internal fun TvButtonsSample(modifier: Modifier = Modifier) {
    Row(modifier.padding(VelvetSpacing.xl), horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.lg)) {
        TvPillButton(
            "Play",
            onClick = {},
            modifier = Modifier.testTag("button:play"),
            style = ButtonStyle.Primary,
            icon = PhosphorIcon.Play,
            detail = "1 h 38 min",
        )
        TvPillButton("Streams", onClick = {}, modifier = Modifier.testTag("button:streams"), icon = PhosphorIcon.Layers)
        TvPillButton(
            "Trailer",
            onClick = {},
            modifier = Modifier.testTag("button:trailer"),
            icon = PhosphorIcon.Trailer,
        )
        TvCircleIconButton(PhosphorIcon.Plus, "Add to library", {}, Modifier.testTag("button:add"))
        TvCircleIconButton(PhosphorIcon.Info, "Details", {}, Modifier.testTag("button:info"), ButtonStyle.Primary)
    }
}

/**
 * Two rows of TV cards as a screen lays them out: posters, then wide cards with labels, each row with a heading and
 * room around it for the focus style's light. Tags are `poster:<n>` and `wide:<n>`; the first card of each row is
 * pinned to the left edge.
 */
@Composable
internal fun TvCardsSample(modifier: Modifier = Modifier) {
    val room = VelvetTheme.focusStyle.reach
    Column(modifier.padding(horizontal = room, vertical = VelvetSpacing.xl)) {
        RowHeading("Popular movies")
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md + 2.dp)) {
            repeat(POSTERS) { index ->
                TvCard(
                    artwork = rememberSampleArtwork(index),
                    contentDescription = "Poster $index",
                    onClick = {},
                    modifier = Modifier.testTag("poster:$index"),
                    pivot = if (index == 0) CardPivot.Start else CardPivot.Center,
                )
            }
        }
        Spacer(Modifier.height(room))
        RowHeading("Continue watching")
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md + 2.dp)) {
            repeat(WIDES) { index ->
                TvCard(
                    artwork = rememberSampleArtwork(index, width = 480, height = 270),
                    contentDescription = "Episode $index",
                    onClick = {},
                    modifier = Modifier.testTag("wide:$index"),
                    kind = CardKind.Wide,
                    pivot = if (index == 0) CardPivot.Start else CardPivot.Center,
                    label = { CardLabel("Episode ${index + 1}", "31 min left") },
                )
            }
        }
    }
}

private const val POSTERS = 5
private const val WIDES = 3

@Composable
private fun RowHeading(text: String) {
    Column {
        BasicText(text, style = VelvetTheme.typography.titleLarge)
        // The gap to the scaled card's top is the standard 20 dp; the card grows by up to 10 dp above its own top.
        Spacer(Modifier.height(VelvetSpacing.tvRowHeadingGap + VelvetSpacing.sm))
    }
}

@Composable
internal fun CardLabel(title: String, subtitle: String) {
    Column(Modifier.padding(top = VelvetSpacing.sm)) {
        BasicText(title, style = VelvetTheme.typography.titleMedium)
        BasicText(subtitle, style = VelvetTheme.typography.bodySmall)
    }
}
