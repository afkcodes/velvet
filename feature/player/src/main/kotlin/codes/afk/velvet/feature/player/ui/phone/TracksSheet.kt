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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetActionGroup
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoiceGroup
import codes.afk.velvet.core.designsystem.component.SheetGroup
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.component.SwitchSize
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SoundUi
import codes.afk.velvet.feature.player.TrackRowUi
import codes.afk.velvet.feature.player.TuningActions
import codes.afk.velvet.feature.player.delayLabel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

// A switch's row as a sheet's choice is (`.pick`): at least 62 tall, its words 16 in and 12 from the switch.
private val SwitchRowHeight = 62.dp
private val SwitchRowSide = 16.dp
private val SwitchRowVertical = 10.dp
private val WordsToSwitch = 12.dp
private val RuleWidth = 1.dp

/** What the sheet says under the switches stands where their words do: the group's 12 and the row's 16. */
private val NoteSide = 28.dp

/** A switch that can't act is drawn faint; its words stay readable in tertiary. */
private const val INACTIVE_SWITCH = .4f

/**
 * Subtitles & Audio: the two lists one under the other, each under its name, the track playing ticked and each said in
 * full ("English · Dolby Digital Plus 5.1 · Atmos"); under each, its delay, and under the audio's, night mode and
 * dialogue boost. Choosing a track lowers the sheet. Opened from Audio ([opensAtAudio]) it opens scrolled to the audio.
 * Stacked rather than side by side, measured: at the sheet's 600 dp two columns leave a track's name 210 dp (a column's
 * group, its row's padding and the tick), and "English · Dolby Digital Plus 5.1 · Atmos" needs 265 in the choice's
 * type, "Português (Brasil) · Dolby Digital Plus 5.1 · Atmos" 341, so every surround track would wrap; one under the
 * other they have 510 and stand on one line, and the one layout serves the phone upright too.
 */
@Composable
internal fun TracksSheet(state: PlayerUiState, actions: PlayerActions, opensAtAudio: Boolean) {
    val scroll = rememberScrollState()
    val audio = remember { AudioPlace() }
    LaunchedEffect(audio.top) { if (opensAtAudio && audio.top >= 0) scroll.scrollTo(audio.top) }
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).testTag("player:tracks")) {
        TrackSection(
            R.string.player_subtitles,
            state.subtitleTracks,
            { actions.transport.onSelectSubtitle(it.id) },
            SheetAction(
                RemixIcon.Captions,
                stringResource(R.string.player_subtitle_delay),
                { actions.controls.onOpenPanel(PlayerPanel.SubtitleDelay) },
                value = delayLabel(state.tuning.subtitleDelayMs),
            ),
        )
        TrackSection(
            R.string.player_audio,
            state.audioTracks,
            { row -> row.id?.let(actions.transport::onSelectAudio) },
            SheetAction(
                RemixIcon.Clock,
                stringResource(R.string.player_audio_delay),
                { actions.controls.onOpenPanel(PlayerPanel.AudioDelay) },
                value = delayLabel(state.tuning.audioDelayMs),
            ),
            Modifier.onPlaced { audio.top = it.positionInParent().y.toInt() },
        )
        SoundSwitches(state.sound, actions.tuning)
        Spacer(Modifier.height(sheetFoot()))
    }
}

/** Where the audio's section starts in the scrolled sheet, once it is placed; -1 until then. */
private class AudioPlace {
    var top by mutableIntStateOf(-1)
}

/** A list of tracks under its name, the one playing ticked, and the row of its delay under it. */
@Composable
private fun TrackSection(
    @StringRes name: Int,
    rows: ImmutableList<TrackRowUi>,
    onChoose: (TrackRowUi) -> Unit,
    delay: SheetAction,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SheetTitle(stringResource(name))
        SheetChoiceGroup(
            rows.map { row -> SheetChoice(row.label, { onChoose(row) }, selected = row.selected) }.toImmutableList()
        )
        SheetActionGroup(persistentListOf(delay), Modifier.padding(top = GroupGap))
    }
}

/**
 * Night mode and dialogue boost, under the audio, in a group of the sheet: a row each, its name and what it does, and
 * the switch the whole row turns. While the sound goes to the sound system as it is ([SoundUi.passedThrough]) neither
 * can act: both are quiet and one line under them says why.
 */
@Composable
private fun SoundSwitches(sound: SoundUi, actions: TuningActions) {
    val active = !sound.passedThrough
    Column(Modifier.padding(top = GroupGap)) {
        SheetGroup {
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
                Modifier.ruleAbove().testTag("player:dialogue-boost"),
            )
        }
        if (!active) {
            BasicText(
                stringResource(R.string.player_sound_passed_through),
                Modifier.padding(start = NoteSide, end = NoteSide, top = GroupGap)
                    .testTag("player:sound-passed-through"),
                style = VelvetTheme.typography.sheetExplainer,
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
    val type = VelvetTheme.typography
    // The switch's thumb widens while its row is pressed, as Settings' do.
    val press = remember { PressSource() }
    Row(
        modifier
            .fillMaxWidth()
            .rowPress(onToggle, enabled = active, role = Role.Switch, source = press)
            .heightIn(min = SwitchRowHeight)
            .padding(horizontal = SwitchRowSide, vertical = SwitchRowVertical),
        horizontalArrangement = Arrangement.spacedBy(WordsToSwitch),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val title = if (active) type.sheetAction else type.sheetAction.copy(color = VelvetColors.fg3)
            BasicText(stringResource(name), style = title)
            BasicText(stringResource(line), style = type.rowDetail)
        }
        VelvetSwitch(on, Modifier.alpha(if (active) 1f else INACTIVE_SWITCH), press, SwitchSize.Large)
    }
}

/** The hairline over a row of the group, from where its words start, as between a sheet's choices. */
private fun Modifier.ruleAbove(): Modifier = drawBehind {
    drawLine(VelvetColors.rule, Offset(SwitchRowSide.toPx(), 0f), Offset(size.width, 0f), RuleWidth.toPx())
}
