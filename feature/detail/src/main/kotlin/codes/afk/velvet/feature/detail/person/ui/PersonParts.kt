package codes.afk.velvet.feature.detail.person.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.person.PersonActions
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.PersonProblem
import kotlinx.coroutines.delay

private const val PROBLEM_MILLIS = 4_000L
private val NoticeMargin = 16.dp
private val NoticePadding = 16.dp

/** Why a title did not open, at the foot of the page on the paper's raised surface; it goes by itself after a while. */
@Composable
internal fun PersonNotice(problem: PersonProblem?, actions: PersonActions, modifier: Modifier = Modifier) {
    if (problem == null) return
    LaunchedEffect(problem) {
        delay(PROBLEM_MILLIS)
        actions.onProblemShown()
    }
    val colors = VelvetTheme.colors
    BasicText(
        stringResource(problem.words),
        modifier
            .padding(NoticeMargin)
            .background(colors.surface2, VelvetShapes.md)
            .padding(NoticePadding)
            .testTag("person:problem"),
        style = VelvetTheme.type.body,
        color = { colors.fg },
    )
}

/** Why the page did not load. */
@get:StringRes
internal val PersonContent.Failed.words: Int
    get() = if (refused) R.string.person_refused_body else R.string.person_failed_body

@get:StringRes
private val PersonProblem.words: Int
    get() =
        when (this) {
            PersonProblem.NotOnImdb -> R.string.person_not_on_imdb
            PersonProblem.CouldNotOpen -> R.string.person_could_not_open
        }
