package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ui.name
import kotlinx.collections.immutable.toImmutableList

/** What the chapters' sheet is about, so a test can tell whether it is up. */
internal const val CHAPTERS_SHEET = "chapters"

/**
 * How the phone lists the video's [chapters]: on the app's one sheet, as a setting's choices are, each with its name
 * (its place for one the file leaves unnamed) and where it starts, the one playing ticked and in the middle of the
 * list. Choosing one calls [onChoose] with its index and lowers the sheet. Null where there is no sheet (a screen shown
 * alone): nothing then offers the chapters.
 */
@Composable
internal fun rememberShowChapters(chapters: ChaptersUi, onChoose: (Int) -> Unit): (() -> Unit)? {
    val sheet = LocalSheet.current ?: return null
    val resources = LocalResources.current
    val title = stringResource(R.string.player_chapters)
    val choose by rememberUpdatedState(onChoose)
    return remember(sheet, chapters, resources, title) {
        {
            val choices =
                chapters.list
                    .mapIndexed { index, chapter ->
                        SheetChoice(
                            chapter.name(index, resources),
                            onClick = { choose(index) },
                            value = chapter.time,
                            selected = index == chapters.current,
                        )
                    }
                    .toImmutableList()
            sheet.show(
                SheetContent(head = { SheetTitle(title) }, body = { SheetChoices(choices) }, tag = CHAPTERS_SHEET)
            )
        }
    }
}
