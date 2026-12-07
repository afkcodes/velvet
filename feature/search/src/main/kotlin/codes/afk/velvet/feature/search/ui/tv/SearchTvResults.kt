package codes.afk.velvet.feature.search.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.RowGlyph
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.hanji.TvRowInks
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.TvGridPoster
import codes.afk.velvet.feature.search.Missed
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.SearchUiState
import codes.afk.velvet.feature.search.ui.Note
import codes.afk.velvet.feature.search.ui.ResultNotes
import codes.afk.velvet.feature.search.ui.sentence
import kotlinx.collections.immutable.ImmutableList

private val PosterWidth = 118.dp
private val PosterGap = 14.dp
private const val POSTER_ASPECT = 2f / 3f
private const val SKELETONS = 4

// A focused row's fill reaches 14 dp past its words and its ring 2 dp past that: the list reaches 18 dp past the
// column on each side, its rows 4 dp in, so neither is cut while the words stand in the column.
private val RowInset = 14.dp
private val RingRoom = 4.dp
private val Bleed = RowInset + RingRoom
private val RowVertical = 11.dp
private val RowGap = 12.dp
private val RecentGlyph = 18.dp

/** Room for a poster's growth and shadow above and below its row. */
private val PosterRoom = 16.dp
private val SectionGap = 8.dp

/** A message stands in this much of the pane's height. */
private val MessageHeight = 300.dp

/**
 * The right of TV Search: the recent searches with nothing typed (or what to type when there are none), still blocks
 * while the add-ons are asked, what was found as rows of posters, or a message when nothing was; and under the results
 * what did not answer, with Try again.
 */
@Composable
internal fun TvResults(state: SearchUiState, actions: SearchActions, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().testTag("search:results")) {
        when (val content = state.content) {
            SearchContent.Idle ->
                if (state.recent.isEmpty()) {
                    EmptyState(
                        VelvetGlyph.Search,
                        stringResource(R.string.search_hint_title),
                        stringResource(R.string.search_hint_body),
                        Modifier.height(MessageHeight).testTag("search:hint"),
                    )
                } else {
                    ResultList { recents(state.recent, actions) }
                }
            SearchContent.Searching -> Searching()
            is SearchContent.Empty -> NothingFound(state.query, content, actions)
            is SearchContent.Found ->
                ResultList {
                    titlesRow("movies", R.string.search_movies, R.string.search_none_movies, content.movies, actions)
                    titlesRow("series", R.string.search_series, R.string.search_none_series, content.series, actions)
                    item(key = "notes", contentType = "notes") {
                        ResultNotes(
                            content.lines,
                            content.missed,
                            Modifier.padding(start = RowInset, top = RowVertical),
                        ) {
                            TvMissedNote(content.missed, actions::onRetryMissed)
                        }
                    }
                }
        }
    }
}

/** The results' lazy list, reaching past the column so a focused row is never cut. */
@Composable
private fun ResultList(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().bleed(Bleed),
        contentPadding = PaddingValues(start = RingRoom, end = RingRoom, top = RingRoom, bottom = VelvetSpacing.s6),
        verticalArrangement = Arrangement.spacedBy(SectionGap),
        content = content,
    )
}

/** Lays this out [by] wider on each side than its column, and places it so its column stays where it was. */
private fun Modifier.bleed(by: Dp): Modifier = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + extra * 2))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra, 0) }
}

@Composable
private fun Searching() {
    Row(
        Modifier.padding(top = PosterRoom).testTag("search:searching"),
        horizontalArrangement = Arrangement.spacedBy(PosterGap),
    ) {
        repeat(SKELETONS) {
            Placeholder(Modifier.width(PosterWidth).aspectRatio(POSTER_ASPECT), VelvetShapes.sm)
        }
    }
}

@Composable
private fun NothingFound(query: String, content: SearchContent.Empty, actions: SearchActions) {
    Column(Modifier.testTag("search:empty")) {
        EmptyState(
            VelvetGlyph.Search,
            stringResource(R.string.search_empty_title),
            stringResource(R.string.search_empty_body, query.trim()),
            Modifier.height(MessageHeight),
        )
        ResultNotes(content.lines, content.missed, Modifier.padding(top = VelvetSpacing.s4)) {
            TvMissedNote(content.missed, actions::onRetryMissed)
        }
    }
}

/** What did not answer, and OK on Try again asks only that again; it says it is trying while it does. */
@Composable
private fun TvMissedNote(missed: Missed, onRetry: () -> Unit) {
    if (missed.catalogs.isEmpty()) return
    Column(Modifier.testTag("search:missed"), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s3)) {
        Note(missed.sentence(), warn = true)
        TvPillButton(
            stringResource(if (missed.retrying) R.string.search_trying_again else R.string.search_try_again),
            onRetry,
            Modifier.testTag("search:retry"),
            kind = ButtonKind.Secondary,
            icon = VelvetGlyph.Refresh,
            busy = missed.retrying,
        )
    }
}

private fun LazyListScope.titlesRow(
    key: String,
    heading: Int,
    none: Int,
    titles: ImmutableList<MetaPreview>,
    actions: SearchActions,
) {
    item(key = "$key-header", contentType = "header") {
        SectionHeader(stringResource(heading), Modifier.padding(start = RowInset))
    }
    item(key = key, contentType = "row") {
        if (titles.isEmpty()) {
            val colors = VelvetTheme.colors
            BasicText(
                stringResource(none),
                Modifier.padding(start = RowInset),
                style = VelvetTheme.type.sub,
                color = { colors.fgDim },
            )
        } else {
            LazyRow(
                Modifier.focusRestorer().testTag("search:row:$key"),
                contentPadding = PaddingValues(horizontal = RowInset, vertical = PosterRoom),
                horizontalArrangement = Arrangement.spacedBy(PosterGap),
            ) {
                items(titles, key = { it.id }, contentType = { "poster" }) { title ->
                    TvGridPoster(
                        poster = title.poster,
                        name = title.name,
                        caption = title.releaseInfo,
                        onClick = { actions.onOpen(title) },
                        modifier = Modifier.width(PosterWidth).testTag("search:result:${title.id}"),
                    )
                }
            }
        }
    }
}

private fun LazyListScope.recents(recent: ImmutableList<String>, actions: SearchActions) {
    item(key = "recent-header", contentType = "header") {
        SectionHeader(stringResource(R.string.search_recent), Modifier.padding(start = RowInset, bottom = RowInset))
    }
    items(recent, key = { "recent/$it" }, contentType = { "recent" }) { text ->
        TvListRow(
            onClick = { actions.onRecent(text) },
            modifier = Modifier.fillMaxWidth().testTag("search:recent:$text"),
            onLongClick = { actions.onForgetRecent(text) },
        ) { inks ->
            RecentRow(text, inks)
        }
    }
    item(key = "clear-recent", contentType = "clear") {
        TvListRow(onClick = actions::onClearRecent, Modifier.testTag("search:clear-recent")) { inks ->
            BasicText(
                stringResource(R.string.search_clear_recent),
                Modifier.padding(horizontal = RowInset, vertical = RowVertical),
                style = VelvetTheme.type.rowTitle,
                color = inks.dim,
            )
        }
    }
}

@Composable
private fun RecentRow(text: String, inks: TvRowInks) {
    val colors = VelvetTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = RowInset, vertical = RowVertical),
        horizontalArrangement = Arrangement.spacedBy(RowGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowGlyph(VelvetGlyph.Clock, colors.fgDim, inks, Modifier.size(RecentGlyph))
        BasicText(text, style = VelvetTheme.type.rowTitle, color = inks.fg, maxLines = 1)
    }
}
