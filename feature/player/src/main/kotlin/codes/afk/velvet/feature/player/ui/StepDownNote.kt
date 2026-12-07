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
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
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
 * The step down on TV: the notice in a note, as "Getting ready" stands, or the offer, a button as the controls' own
 * are, which [focus] reaches from the controls (Up from the seek bar under it) and OK takes ([onTake]).
 */
@Composable
internal fun StepDownNote(
    stepDown: StepDownUi,
    onTake: () -> Unit,
    focus: FocusRequester,
    modifier: Modifier = Modifier,
) {
    if (stepDown.offered) {
        TvPillButton(
            stepDown.words(),
            onTake,
            modifier.focusRequester(focus).testTag("player:step-down"),
            kind = ButtonKind.Over,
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

/** Words over the film on TV that only say something, in a pill carrying its own dark ("Getting ready"). */
@Composable
internal fun TvNote(words: String, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.onScrim
    Box(modifier.overFill().padding(horizontal = VelvetSpacing.s5, vertical = VelvetSpacing.s3)) {
        BasicText(words, style = VelvetTheme.type.body, color = { ink })
    }
}
