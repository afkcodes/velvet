package codes.afk.velvet.core.designsystem.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.icon.PhosphorIcon
import codes.afk.velvet.core.designsystem.phone.PhoneCard
import codes.afk.velvet.core.designsystem.phone.PhoneCircleIconButton
import codes.afk.velvet.core.designsystem.phone.PhonePillButton
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme

/** The phone's detail actions: a full-width primary with a detail, then secondaries. Tags are `button:<name>`. */
@Composable
internal fun PhoneButtonsSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(VelvetSpacing.lg), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
            PhonePillButton(
                "Play",
                onClick = {},
                modifier = Modifier.weight(1f).testTag("button:play"),
                style = ButtonStyle.Primary,
                icon = PhosphorIcon.Play,
                detail = "1 h 38 min",
            )
            PhoneCircleIconButton(PhosphorIcon.Plus, "Add to library", {}, Modifier.testTag("button:add"))
            PhoneCircleIconButton(
                PhosphorIcon.Info,
                "Details",
                {},
                Modifier.testTag("button:info"),
                ButtonStyle.Primary,
            )
        }
        PhonePillButton(
            "Streams",
            onClick = {},
            modifier = Modifier.fillMaxWidth().testTag("button:streams"),
            icon = PhosphorIcon.Layers,
        )
    }
}

/** Posters and wide cards on the phone, with labels. Tags are `poster:<n>` and `wide:<n>`. */
@Composable
internal fun PhoneCardsSample(modifier: Modifier = Modifier) {
    Column(modifier.padding(VelvetSpacing.lg), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xl)) {
        BasicText("Popular movies", style = VelvetTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
            repeat(POSTERS) { index ->
                PhoneCard(
                    artwork = rememberSampleArtwork(index),
                    contentDescription = "Poster $index",
                    onClick = {},
                    modifier = Modifier.testTag("poster:$index"),
                )
            }
        }
        BasicText("Continue watching", style = VelvetTheme.typography.titleLarge)
        PhoneCard(
            artwork = rememberSampleArtwork(1, width = 480, height = 270),
            contentDescription = "Episode",
            onClick = {},
            modifier = Modifier.testTag("wide:0"),
            kind = CardKind.Wide,
            label = { CardLabel("Episode 1", "31 min left") },
        )
    }
}

private const val POSTERS = 3
