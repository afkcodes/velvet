package codes.afk.velvet.feature.player.ui.phone

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SwitchSize
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.TuningActions

// As the panel's choices (`.opt`): 10 in, 8 between the words and the switch; two lines need 56 for a 48 dp target.
// Scrolled to its end, the list keeps its last words as far from the screen's foot as the delay links keep theirs.
private val SwitchesAbove = 8.dp
private val SwitchesBelow = 16.dp
private val SwitchRowHeight = 56.dp
private val RowInset = 10.dp
private val WordsToSwitch = 8.dp
private val WhyAbove = 4.dp

/** A switch that can't act is drawn faint; its words stay readable in tertiary. */
private const val INACTIVE_SWITCH = .4f

/**
 * Night mode and dialogue boost, under the audio tracks: a row each, its name and what it does, and the switch the
 * whole row turns. While the sound goes to the sound system as it is ([SoundUi.passedThrough]) neither can act: both
 * are quiet and one line says why.
 */
@Composable
internal fun SoundSwitches(sound: SoundUi, actions: TuningActions) {
    val active = !sound.passedThrough
    Column(Modifier.padding(top = SwitchesAbove, bottom = SwitchesBelow)) {
        SoundSwitch(
            R.string.player_night_mode,
            R.string.player_night_mode_line,
            sound.nightMode,
            active,
            { actions.onSetNightMode(!sound.nightMode) },
            Modifier.testTag("player:night-mode"),
        )
        SoundSwitch(
            R.string.player_dialogue_boost,
            R.string.player_dialogue_boost_line,
            sound.dialogueBoost,
            active,
            { actions.onSetDialogueBoost(!sound.dialogueBoost) },
            Modifier.testTag("player:dialogue-boost"),
        )
        if (!active) {
            Spacer(Modifier.height(WhyAbove))
            BasicText(
                stringResource(R.string.player_sound_passed_through),
                Modifier.padding(horizontal = RowInset).testTag("player:sound-passed-through"),
                style = VelvetTheme.typography.player.choiceNote.copy(color = VelvetColors.fg2),
            )
        }
    }
}

@Composable
private fun SoundSwitch(
    @StringRes name: Int,
    @StringRes line: Int,
    on: Boolean,
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = VelvetTheme.typography.player
    // The switch's thumb widens while its row is pressed, as Settings' do.
    val press = remember { PressSource() }
    Row(
        modifier
            .fillMaxWidth()
            .rowPress(onToggle, enabled = active, role = Role.Switch, contentInset = RowInset, source = press)
            .heightIn(min = SwitchRowHeight)
            .padding(horizontal = RowInset),
        horizontalArrangement = Arrangement.spacedBy(WordsToSwitch),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val title = if (active) typography.choice else typography.choice.copy(color = VelvetColors.fg3)
            BasicText(stringResource(name), style = title)
            BasicText(stringResource(line), style = typography.choiceNote)
        }
        VelvetSwitch(on, Modifier.alpha(if (active) 1f else INACTIVE_SWITCH), press, SwitchSize.Large)
    }
}
