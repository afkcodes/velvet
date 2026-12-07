package codes.afk.velvet.feature.player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.fog.glassOverVideo
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.feature.player.PlaceholderNoteUi
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.StepDownUi

/** "Switched to 1080p to keep playing", or, offered, "Switch to 1080p to keep playing": the step down in words. */
@Composable
internal fun StepDownUi.words(): String =
    stringResource(
        when {
            offered && sameHeight -> R.string.player_switch_to_lighter
            offered -> R.string.player_switch_to
            sameHeight -> R.string.player_switched_to_lighter
            else -> R.string.player_switched_to
        },
        quality,
    )

/**
 * The step down on TV: the notice on its glass, as "Getting ready" stands, or the offer, a button as the controls' own
 * are, which [focus] reaches from the controls (Up from the buttons under it) and OK takes ([onTake]).
 */
@Composable
internal fun StepDownNote(
    stepDown: StepDownUi,
    onTake: () -> Unit,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    if (stepDown.offered) {
        TvButton(
            stepDown.words(),
            onTake,
            modifier.focusRequester(focus).testTag("player:step-down"),
            style = ButtonStyle.OverVideo,
            icon = VelvetGlyph.Layers,
        )
    } else {
        TvNote(stepDown.words(), modifier.testTag("player:stepped-down"))
    }
}

/** "That source wasn't the real film. Playing the next one." */
@Composable
internal fun PlaceholderNoteUi.words(): String =
    stringResource(if (episode) R.string.player_not_the_episode else R.string.player_not_the_film)

/** Words over the film on TV that only say something, on the glass "Getting ready" stands on. */
@Composable
internal fun TvNote(words: String, modifier: Modifier = Modifier) {
    Box(
        modifier.glassOverVideo(VelvetShapes.pill).padding(horizontal = VelvetSpacing.xl, vertical = VelvetSpacing.md)
    ) {
        BasicText(words, style = VelvetTheme.typography.cardTitle)
    }
}
