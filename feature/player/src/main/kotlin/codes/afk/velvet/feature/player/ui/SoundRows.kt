package codes.afk.velvet.feature.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.TuningActions
import kotlinx.coroutines.launch

/** A switch that can't act is drawn faint; its words stay readable in tertiary. */
private const val INACTIVE_SWITCH = .4f

/**
 * Night mode and dialogue boost as rows of the TV's audio panel, under its tracks: OK turns one on or off, and the row
 * keeps focus. While the sound goes to the sound system as it is ([SoundUi.passedThrough]) OK does nothing, both are
 * quiet, and one line under them says why, brought into view with the last of them. The profile build's listening test
 * ([SoundUi.listeningTest]) is a third row under them, when the build offers it.
 */
internal fun LazyListScope.soundRows(sound: SoundUi, tuning: TuningActions) {
    val active = !sound.passedThrough
    item(key = "night-mode", contentType = "switch") {
        SwitchRow(
            stringResource(R.string.player_night_mode),
            stringResource(R.string.player_night_mode_line),
            sound.nightMode,
            active,
            { tuning.onSetNightMode(!sound.nightMode) },
            Modifier.testTag("panel:night-mode"),
        )
    }
    item(key = "dialogue-boost", contentType = "switch") {
        val why = remember { BringIntoViewRequester() }
        val scope = rememberCoroutineScope()
        SwitchRow(
            stringResource(R.string.player_dialogue_boost),
            stringResource(R.string.player_dialogue_boost_line),
            sound.dialogueBoost,
            active,
            { tuning.onSetDialogueBoost(!sound.dialogueBoost) },
            Modifier.testTag("panel:dialogue-boost").onFocusChanged {
                if (it.isFocused && !active) scope.launch { why.bringIntoView() }
            },
        )
        if (!active) PassedThrough(Modifier.bringIntoViewRequester(why))
    }
    val test = sound.listeningTest ?: return
    item(key = "listening-test", contentType = "switch") {
        SwitchRow(
            test.name,
            test.line,
            test.on,
            active,
            { tuning.onSetHandToSystem(!test.on) },
            Modifier.testTag("panel:listening-test"),
        )
    }
}

@Composable
private fun SwitchRow(
    name: String,
    line: String,
    on: Boolean,
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val typography = VelvetTheme.typography
    TvListRow({ if (active) onToggle() }, modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                BasicText(
                    name,
                    style = typography.cardTitle.copy(color = if (active) VelvetColors.fg2 else VelvetColors.fg3),
                )
                BasicText(line, style = typography.meta)
            }
            VelvetSwitch(on, Modifier.alpha(if (active) 1f else INACTIVE_SWITCH))
        }
    }
}

/** Why neither switch acts: the sound is played by the sound system, as it is. */
@Composable
private fun PassedThrough(modifier: Modifier = Modifier) {
    BasicText(
        stringResource(R.string.player_sound_passed_through),
        modifier
            .padding(horizontal = VelvetSpacing.lg, vertical = VelvetSpacing.sm)
            .testTag("panel:sound-passed-through"),
        style = VelvetTheme.typography.meta.copy(color = VelvetColors.fg2),
    )
}
