package codes.afk.velvet.core.designsystem.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvCard
import codes.afk.velvet.core.designsystem.tv.TvCardRow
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
 * Two rows of TV cards as a screen lays them out: posters, then wide cards with labels, each a `TvCardRow` with a
 * heading. Tags are `poster:<n>` and `wide:<n>`; the row pins the focused card to its left edge.
 */
@Composable
internal fun TvCardsSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = VelvetSpacing.xl)) {
        TvCardRow(count = POSTERS, key = { it }, heading = { RowHeading("Popular movies") }) { index ->
            TvCard(
                artwork = rememberSampleArtwork(index),
                contentDescription = "Poster $index",
                onClick = {},
                modifier = Modifier.testTag("poster:$index"),
            )
        }
        TvCardRow(
            count = WIDES,
            key = { it },
            kind = CardKind.Wide,
            heading = { RowHeading("Continue watching") },
        ) { index ->
            TvCard(
                artwork = rememberSampleArtwork(index, width = 480, height = 270),
                contentDescription = "Episode $index",
                onClick = {},
                modifier = Modifier.testTag("wide:$index"),
                kind = CardKind.Wide,
                label = { CardLabel("Episode ${index + 1}", "31 min left") },
            )
        }
    }
}

private const val POSTERS = 7
private const val WIDES = 4

/** A row's heading, aligned with its first card; the row itself keeps the gap below it. */
@Composable
internal fun RowHeading(text: String) {
    BasicText(
        text,
        modifier = Modifier.padding(start = VelvetSpacing.tvEdge),
        style = VelvetTheme.typography.titleLarge,
    )
}

@Composable
internal fun CardLabel(title: String, subtitle: String) {
    Column(Modifier.padding(top = VelvetSpacing.sm)) {
        BasicText(title, style = VelvetTheme.typography.titleMedium)
        BasicText(subtitle, style = VelvetTheme.typography.bodySmall)
    }
}
