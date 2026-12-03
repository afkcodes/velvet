package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.model.PictureFit
import codes.afk.velvet.feature.player.ChapterJump
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SPEEDS
import codes.afk.velvet.feature.player.SleepChoice
import codes.afk.velvet.feature.player.TuningUi
import codes.afk.velvet.feature.player.speedLabel
import codes.afk.velvet.feature.player.ui.name
import kotlinx.collections.immutable.toImmutableList

private const val MINUTES_15 = 15
private const val MINUTES_30 = 30
private const val MINUTES_60 = 60

// The sheets of a single choice, each under its name (the sheet's head): the one set ticked and, in a list longer than
// the sheet, scrolled to the middle of it; choosing one lowers the sheet.

/** Speed: every speed, the one playing ticked. */
@Composable
internal fun SpeedChoices(speed: Float, actions: PlayerActions) {
    SheetChoices(
        SPEEDS.map { choice ->
                SheetChoice(speedLabel(choice), { actions.tuning.onSetSpeed(choice) }, selected = choice == speed)
            }
            .toImmutableList()
    )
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

/** What a picture fit is called: "Fit", "Fill", "Crop to 2.39:1". */
@Composable internal fun fitName(fit: PictureFit): String = stringResource(FitChoices.first { it.fit == fit }.name)

/** Picture: what the picture does with the screen, each with what it does under its name, the one set ticked. */
@Composable
internal fun FitChoices(fit: PictureFit, actions: PlayerActions) {
    val resources = LocalResources.current
    SheetChoices(
        FitChoices.map { choice ->
                SheetChoice(
                    resources.getString(choice.name),
                    { actions.tuning.onSetFit(choice.fit) },
                    meaning = choice.note?.let(resources::getString),
                    selected = choice.fit == fit,
                )
            }
            .toImmutableList()
    )
}

/** Sleep timer: off, at the end of the episode, or after a time; the one set ticked, with the minutes it has left. */
@Composable
internal fun SleepChoices(tuning: TuningUi, actions: PlayerActions) {
    val left = tuning.sleepMinutesLeft?.let { stringResource(R.string.player_sleep_left, it) }
    SheetChoices(
        SleepChoice.entries
            .map { choice ->
                val on = choice == tuning.sleep
                SheetChoice(
                    sleepName(choice),
                    { actions.tuning.onSetSleep(choice) },
                    selected = on,
                    value = left?.takeIf { on },
                )
            }
            .toImmutableList()
    )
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

/**
 * Chapters (More's row): the file's chapters, each with its name (its place for one the file leaves unnamed) and where
 * it starts at the row's end, the one playing ticked and, in a long list, in the middle of it. A tap plays from that
 * chapter's start.
 */
@Composable
internal fun ChapterChoices(chapters: ChaptersUi, actions: PlayerActions) {
    val resources = LocalResources.current
    SheetChoices(
        chapters.list
            .mapIndexed { index, chapter ->
                SheetChoice(
                    chapter.name(index, resources),
                    { actions.transport.onChapter(ChapterJump.To(index)) },
                    selected = index == chapters.current,
                    value = chapter.time,
                )
            }
            .toImmutableList()
    )
}
