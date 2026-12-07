package codes.afk.velvet.feature.detail.person.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.PersonTitle
import codes.afk.velvet.core.ui.PersonPhoto
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.TvGridPoster
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.person.PersonActions
import codes.afk.velvet.feature.detail.person.PersonContent
import codes.afk.velvet.feature.detail.person.PersonUiState
import codes.afk.velvet.feature.detail.person.key
import codes.afk.velvet.feature.detail.person.ui.PersonNotice
import codes.afk.velvet.feature.detail.person.ui.words
import kotlinx.collections.immutable.ImmutableList

// The grid is the Library's; the person stands above it.
private const val COLUMNS = 6
private val ColumnGap = 18.dp
private val RowGap = 22.dp
private val PhotoSize = 120.dp
private val PhotoGap = 24.dp
private val WordsWidth = 600.dp
private val WordsGap = 6.dp
private const val BIOGRAPHY_LINES = 4
private val MessageTop = 12.dp

/**
 * A person's page on TV: who they are across the top, and under it what they were in, six posters a line, which scroll.
 * Focus starts on the first poster, and comes back to the one that opened a title's page. Where there is no poster it
 * is on the page's one button.
 */
@Composable
internal fun PersonTvScreen(state: PersonUiState, actions: PersonActions, modifier: Modifier = Modifier) {
    VelvetTheme(FormFactor.Tv) {
        Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:person")) {
            Column(Modifier.fillMaxSize()) {
                Who(state, Modifier.padding(start = VelvetSpacing.tvEdge, end = VelvetSpacing.tvEdge, top = 24.dp))
                when (val content = state.content) {
                    PersonContent.Loading -> Unit
                    is PersonContent.Failed -> Message(content.words, UiR.string.sources_try_again, actions::onRetry)
                    is PersonContent.Loaded ->
                        if (content.titles.isEmpty()) {
                            Message(R.string.person_no_titles, R.string.detail_back, actions::onBack)
                        } else {
                            Titles(content.titles, actions)
                        }
                }
            }
            PersonNotice(state.problem, actions, Modifier.align(Alignment.BottomCenter))
        }
    }
}

@Composable
private fun Who(state: PersonUiState, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(modifier, Arrangement.spacedBy(PhotoGap), Alignment.CenterVertically) {
        PersonPhoto(state.photo, PhotoSize)
        Column(Modifier.width(WordsWidth), Arrangement.spacedBy(WordsGap)) {
            BasicText(state.name, Modifier.testTag("person:name"), style = type.title, color = { colors.fg })
            (state.content as? PersonContent.Loaded)?.biography?.let {
                BasicText(
                    it,
                    Modifier.testTag("person:biography"),
                    style = type.story,
                    color = { colors.fgDim },
                    maxLines = BIOGRAPHY_LINES,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Titles(titles: ImmutableList<PersonTitle>, actions: PersonActions) {
    val start = remember { FocusRequester() }
    // The poster that opened a title's page has focus again when the viewer comes back from it.
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val focused = titles.firstOrNull { it.key == opened } ?: titles.first()
    LaunchedEffect(Unit) {
        withFrameNanos {}
        start.requestFocus()
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        modifier = Modifier.fillMaxSize().focusRestorer().testTag("person:grid"),
        contentPadding = PaddingValues(horizontal = VelvetSpacing.tvEdge, vertical = VelvetSpacing.s6),
        horizontalArrangement = Arrangement.spacedBy(ColumnGap),
        verticalArrangement = Arrangement.spacedBy(RowGap),
    ) {
        items(titles, key = { it.key }, contentType = { "poster" }) { title ->
            TvGridPoster(
                title.poster,
                title.name,
                title.name,
                {
                    opened = title.key
                    actions.onOpen(title)
                },
                Modifier.testTag("person:title:${title.key}")
                    .then(if (title == focused) Modifier.focusRequester(start) else Modifier),
            )
        }
    }
}

/** Nothing to show: one sentence and the one way on, which has focus. */
@Composable
private fun Message(body: Int, button: Int, onClick: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        focus.requestFocus()
    }
    Column(
        Modifier.padding(start = VelvetSpacing.tvEdge, top = VelvetSpacing.s6).width(WordsWidth),
        verticalArrangement = Arrangement.spacedBy(MessageTop),
    ) {
        val colors = VelvetTheme.colors
        BasicText(stringResource(body), style = VelvetTheme.type.story, color = { colors.fgDim })
        TvPillButton(
            stringResource(button),
            onClick,
            Modifier.focusRequester(focus).testTag("btn:person"),
            kind = ButtonKind.Primary,
        )
    }
}
