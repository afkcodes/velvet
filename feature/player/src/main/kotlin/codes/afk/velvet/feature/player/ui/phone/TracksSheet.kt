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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ScrollFadeLength
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetActionGroup
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoiceGroup
import codes.afk.velvet.core.designsystem.component.SheetInk
import codes.afk.velvet.core.designsystem.component.SwitchSize
import codes.afk.velvet.core.designsystem.component.VelvetSwitch
import codes.afk.velvet.core.designsystem.component.scrollFade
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

// A switch's row as a sheet's choice is (`.pick`): at least 62 tall, its words as far in as the sheet's title and 12
// from the switch, a hairline over it from where its words start to as far from the other side.
private val SwitchRowHeight = 62.dp
private val SwitchRowVertical = 10.dp
private val WordsToSwitch = 12.dp
private val RuleWidth = 1.dp

// A list's name, the TV's panels' kicker (`eyebrow`, set uppercase), as far in as the rows' words: 4 under the
// panel's name for the first, a group's gap and as much again over the second, 8 over its rows.
private val FirstLabelTop = 4.dp
private val LabelTop = GroupGap * 2
private val LabelFoot = 8.dp

/** A switch that can't act is drawn faint; its words stay readable in the sheet's quiet ink. */
private const val INACTIVE_SWITCH = .4f

/**
 * Subtitles & Audio, under that name: the two lists one under the other, each under its own (the TV's panels' names and
 * order: the subtitles; then the audio, night mode and dialogue boost under its tracks), the track playing ticked and
 * each said in full ("English · Dolby Digital Plus 5.1 · Atmos"), and each list's delay at its end. Choosing a track
 * puts the sheet away. Opened from Audio ([opensAtAudio]) it opens scrolled to the audio. One list under the other
 * because a track's long names need the width: "English · Dolby Digital Plus 5.1 · Atmos" takes 265 dp in the choice's
 * type, which the side panel's 360 dp gives it on one line (286), and two columns would not.
 */
@Composable
internal fun TracksSheet(state: PlayerUiState, actions: PlayerActions, opensAtAudio: Boolean) {
    val scroll = rememberScrollState()
    val audio = remember { AudioPlace() }
    val clear = with(LocalDensity.current) { ScrollFadeLength.roundToPx() }
    // The audio's name stands clear of the fade at the list's top.
    LaunchedEffect(audio.top) { if (opensAtAudio && audio.top >= 0) scroll.scrollTo(audio.top - clear) }
    Column(Modifier.fillMaxWidth().scrollFade(scroll).verticalScroll(scroll).testTag("player:tracks")) {
        TrackList(R.string.player_subtitles, state.subtitleTracks, FirstLabelTop) {
            actions.transport.onSelectSubtitle(it.id)
        }
        DelayRow(
            RemixIcon.Captions,
            R.string.player_subtitle_delay,
            state.tuning.subtitleDelayMs,
            { actions.controls.onOpenPanel(PlayerPanel.SubtitleDelay) },
        )
        Column(Modifier.onPlaced { audio.top = it.positionInParent().y.toInt() }) {
            TrackList(R.string.player_audio, state.audioTracks, LabelTop) { row ->
                row.id?.let(actions.transport::onSelectAudio)
            }
            SoundSwitches(state.sound, actions.tuning)
            DelayRow(
                RemixIcon.Clock,
                R.string.player_audio_delay,
                state.tuning.audioDelayMs,
                { actions.controls.onOpenPanel(PlayerPanel.AudioDelay) },
            )
        }
        Spacer(Modifier.height(sheetFoot()))
    }
}

/** Where the audio's list starts in the scrolled sheet, once it is placed; -1 until then. */
private class AudioPlace {
    var top by mutableIntStateOf(-1)
}

/** A list of tracks under its name, [labelTop] under what is above it, the one playing ticked. */
@Composable
private fun TrackList(
    @StringRes name: Int,
    rows: ImmutableList<TrackRowUi>,
    labelTop: Dp,
    onChoose: (TrackRowUi) -> Unit,
) {
    BasicText(
        stringResource(name).uppercase(),
        Modifier.padding(start = SheetWordsSide, end = SheetWordsSide, top = labelTop, bottom = LabelFoot).semantics {
            heading()
        },
        style = VelvetTheme.typography.eyebrow,
    )
    SheetChoiceGroup(
        rows.map { row -> SheetChoice(row.label, { onChoose(row) }, selected = row.selected) }.toImmutableList()
    )
}

/** A list's delay, the row that opens its stepper in this sheet's place, with the delay set at its end. */
@Composable
private fun DelayRow(icon: RemixIcon, @StringRes name: Int, delayMs: Int, open: () -> Unit) {
    SheetActionGroup(
        persistentListOf(SheetAction(icon, stringResource(name), open, value = delayLabel(delayMs))),
        Modifier.padding(top = GroupGap),
    )
}

/**
 * Night mode and dialogue boost, under the audio: a row each, its name and what it does, and the switch the whole row
 * turns. While the sound goes to the sound system as it is ([SoundUi.passedThrough]) neither can act: both are quiet
 * and one line under them says why.
 */
@Composable
private fun SoundSwitches(sound: SoundUi, actions: TuningActions) {
    val active = !sound.passedThrough
    Column(Modifier.padding(top = GroupGap)) {
        SoundSwitch(
            stringResource(R.string.player_night_mode),
            stringResource(R.string.player_night_mode_line),
            sound.nightMode,
            active,
            { actions.onSetNightMode(!sound.nightMode) },
            Modifier.testTag("player:night-mode"),
        )
        SoundSwitch(
            stringResource(R.string.player_dialogue_boost),
            stringResource(R.string.player_dialogue_boost_line),
            sound.dialogueBoost,
            active,
            { actions.onSetDialogueBoost(!sound.dialogueBoost) },
            Modifier.ruleAbove().testTag("player:dialogue-boost"),
        )
        sound.listeningTest?.let { test ->
            SoundSwitch(
                test.name,
                test.line,
                test.on,
                active,
                { actions.onSetHandToSystem(!test.on) },
                Modifier.ruleAbove().testTag("player:listening-test"),
            )
        }
        if (!active) {
            BasicText(
                stringResource(R.string.player_sound_passed_through),
                Modifier.padding(start = SheetWordsSide, end = SheetWordsSide, top = GroupGap)
                    .testTag("player:sound-passed-through"),
                style = VelvetTheme.typography.sheetExplainer.copy(color = SheetInk.quiet),
            )
        }
    }
}

@Composable
private fun SoundSwitch(
    name: String,
    line: String,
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
            .rowPress(onToggle, enabled = active, role = Role.Switch, contentInset = SheetWordsSide, source = press)
            .heightIn(min = SwitchRowHeight)
            .padding(horizontal = SheetWordsSide, vertical = SwitchRowVertical),
        horizontalArrangement = Arrangement.spacedBy(WordsToSwitch),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val quiet = SheetInk.quiet
            val title = if (active) type.sheetAction else type.sheetAction.copy(color = quiet)
            BasicText(name, style = title)
            BasicText(line, style = type.rowDetail.copy(color = quiet))
        }

        VelvetSwitch(on, Modifier.alpha(if (active) 1f else INACTIVE_SWITCH), press, SwitchSize.Large)
    }
}

/** The hairline over a row, from where its words start to as far from the other side, as between a sheet's choices. */
private fun Modifier.ruleAbove(): Modifier = drawBehind {
    val side = SheetWordsSide.toPx()
    drawLine(VelvetColors.rule, Offset(side, 0f), Offset(size.width - side, 0f), RuleWidth.toPx())
}
