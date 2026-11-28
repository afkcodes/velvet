package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SPEEDS
import codes.afk.velvet.feature.player.SleepChoice
import codes.afk.velvet.feature.player.TuningUi
import codes.afk.velvet.feature.player.speedLabel

// `.segrow`: 2 apart and 2 in; each speed 38 tall, at least 52 wide, 10 in.
private val SegmentGap = 2.dp
private val SegmentHeight = 38.dp
private val SegmentMin = 52.dp
private val SegmentInset = 10.dp

private const val MINUTES_15 = 15
private const val MINUTES_30 = 30
private const val MINUTES_60 = 60

/** A single choice is made, and the popover goes. */
private inline fun choose(actions: PlayerActions, make: () -> Unit) {
    make()
    actions.controls.onClosePanel()
}

/** Speed (the mock's `pl-speed`): every speed in a row, the one playing on a Bone pill. Choosing one closes it. */
@Composable
internal fun ColumnScope.SpeedChoices(speed: Float, actions: PlayerActions) {
    val typography = VelvetTheme.typography.player
    PopLabel(stringResource(R.string.player_speed))
    Row(Modifier.padding(SegmentGap), horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
        SPEEDS.forEach { choice ->
            val on = choice == speed
            Box(
                Modifier.pressable({ choose(actions) { actions.tuning.onSetSpeed(choice) } })
                    .height(SegmentHeight)
                    .defaultMinSize(minWidth = SegmentMin)
                    .then(if (on) Modifier.background(VelvetColors.action, VelvetShapes.pill) else Modifier)
                    .padding(horizontal = SegmentInset)
                    .semantics { selected = on }
                    .testTag("player:speed-$choice"),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(speedLabel(choice), style = if (on) typography.speedOn else typography.speed)
            }
        }
    }
}

/** One picture fit: its name and what it does. */
private class FitChoice(val fit: PictureFit, val name: Int, val note: Int?)

private val FitChoices =
    listOf(
        FitChoice(PictureFit.Fit, R.string.player_fit, R.string.player_fit_whole),
        FitChoice(PictureFit.Fill, R.string.player_fill, R.string.player_fill_note),
        FitChoice(PictureFit.Crop239, R.string.player_crop, R.string.player_crop_note),
        FitChoice(PictureFit.Stretch169, R.string.player_stretch, null),
        FitChoice(PictureFit.Original, R.string.player_original, null),
    )

/** Picture (the mock's `pl-fit`): what the picture does with the screen, the one set ticked. Choosing one closes it. */
@Composable
internal fun ColumnScope.FitChoices(fit: PictureFit, actions: PlayerActions) {
    PopLabel(stringResource(R.string.player_picture))
    FitChoices.forEach { choice ->
        MenuItem(
            name = stringResource(choice.name),
            value = choice.note?.let { stringResource(it) },
            on = choice.fit == fit,
            onClick = { choose(actions) { actions.tuning.onSetFit(choice.fit) } },
            modifier = Modifier.testTag("player:fit-${choice.fit.name}"),
        )
    }
}

/** Sleep timer: off, at the end of the episode, or after a time; the one set ticked. Choosing one closes it. */
@Composable
internal fun ColumnScope.SleepChoices(tuning: TuningUi, actions: PlayerActions) {
    PopLabel(stringResource(R.string.player_sleep))
    SleepChoice.entries.forEach { choice ->
        val on = choice == tuning.sleep
        MenuItem(
            name = sleepName(choice),
            value = tuning.sleepMinutesLeft?.takeIf { on }?.let { stringResource(R.string.player_sleep_left, it) },
            on = on,
            onClick = { choose(actions) { actions.tuning.onSetSleep(choice) } },
            modifier = Modifier.testTag("player:sleep-${choice.name}"),
        )
    }
}

/** What a sleep timer choice is called: "Off", "End of episode", "15 min". */
@Composable
internal fun sleepName(choice: SleepChoice): String =
    when (choice) {
        SleepChoice.Off -> stringResource(R.string.player_info_off)
        SleepChoice.EndOfEpisode -> stringResource(R.string.player_sleep_end)
        SleepChoice.Minutes15 -> stringResource(R.string.player_sleep_minutes, MINUTES_15)
        SleepChoice.Minutes30 -> stringResource(R.string.player_sleep_minutes, MINUTES_30)
        SleepChoice.Minutes60 -> stringResource(R.string.player_sleep_minutes, MINUTES_60)
    }
