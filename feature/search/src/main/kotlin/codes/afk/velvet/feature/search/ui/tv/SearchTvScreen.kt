package codes.afk.velvet.feature.search.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvLiftSurface
import codes.afk.velvet.core.designsystem.tv.TvListRow
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.PageMessage
import codes.afk.velvet.core.ui.PosterSkeleton
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.TvGridPoster
import codes.afk.velvet.core.ui.TvTopBar
import codes.afk.velvet.feature.search.Missed
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.SearchUiState
import codes.afk.velvet.feature.search.ui.Note
import codes.afk.velvet.feature.search.ui.ResultNotes
import codes.afk.velvet.feature.search.ui.sentence
import kotlinx.collections.immutable.ImmutableList

private val KeyShape = RoundedCornerShape(8.dp)
private val NavTop = 19.dp
private val PaneTop = 88.dp
private val KeyboardWidth = 300.dp
private val ResultsStart = 390.dp
private val PosterWidth = 118.dp
private const val KEY_COLUMNS = 6
private const val SKELETONS = 6

private val Letters: List<String> = ('a'..'z').map { it.toString() } + "1234567890".map { it.toString() }

/**
 * Search on TV: the field and a letter grid at the left, the results at the right. A letter adds to the query, space
 * and delete are the last two keys. Focus starts on the first letter; Right goes to the results, Left comes back, Up
 * from the letters goes to the top bar and Down from the top bar returns to the letters. With nothing typed the right
 * side lists the recent searches.
 */
@Composable
internal fun SearchTvScreen(
    state: SearchUiState,
    destinations: ImmutableList<TopDestination>,
    actions: SearchActions,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Tv, VelvetTheme.focusStyle) {
        val nav = remember { FocusRequester() }
        val firstKey = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            withFrameNanos {}
            firstKey.requestFocus()
        }
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:search")) {
            Keyboard(state.query, actions, firstKey, nav, Modifier.padding(start = VelvetSpacing.tvEdge, top = PaneTop))
            Results(state, actions, Modifier.padding(start = ResultsStart, top = PaneTop, end = VelvetSpacing.tvEdge))
            TvTopBar(
                brand = stringResource(R.string.search_brand),
                destinations = destinations,
                current = TopDestination.Search,
                onSelect = onSelect,
                navRequester = nav,
                contentRequester = firstKey,
                modifier = Modifier.padding(top = NavTop),
            )
        }
    }
}

@Composable
private fun Keyboard(
    query: String,
    actions: SearchActions,
    first: FocusRequester,
    nav: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.width(KeyboardWidth),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        QueryBar(query)
        Column(Modifier.testTag("search:keys"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (Letters.chunked(KEY_COLUMNS)).forEachIndexed { row, letters ->
                // Up from the first row goes to the page in the top bar; Up from the others moves up a row.
                val up =
                    if (row == 0) Modifier.onPreviewKeyEvent { event -> event.isUp() && nav.requestFocus() }
                    else Modifier
                Row(Modifier.fillMaxWidth().then(up), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    letters.forEachIndexed { column, letter ->
                        val target = if (row == 0 && column == 0) Modifier.focusRequester(first) else Modifier
                        Key(
                            { actions.onQueryChange(query + letter) },
                            Modifier.weight(1f).then(target).testTag("key:$letter"),
                        ) { style, _ ->
                            BasicText(letter, style = style)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Key({ actions.onQueryChange("$query ") }, Modifier.weight(1f).testTag("key:space")) { style, _ ->
                    BasicText(stringResource(R.string.search_space), style = style)
                }
                Key({ actions.onQueryChange(query.dropLast(1)) }, Modifier.weight(1f).testTag("key:delete")) {
                    style,
                    focused ->
                    VelvetIcon(
                        VelvetGlyph.Backspace,
                        stringResource(R.string.search_delete),
                        Modifier.size(18.dp),
                        active = focused,
                        tint = style.color,
                    )
                }
            }
        }
    }
}

private fun KeyEvent.isUp(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionUp

@Composable
private fun QueryBar(query: String) {
    Row(
        Modifier.fillMaxWidth()
            .height(48.dp)
            .background(VelvetColors.card, VelvetShapes.pill)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Search, null, Modifier.size(19.dp), tint = VelvetColors.fg3)
        BasicText(
            query.ifEmpty { stringResource(R.string.search_placeholder) },
            Modifier.testTag("search:query"),
            style =
                VelvetTheme.typography.input.copy(color = if (query.isEmpty()) VelvetColors.fg3 else VelvetColors.fg),
            maxLines = 1,
        )
    }
}

/**
 * One key: transparent at rest, white with page-coloured text while it has focus, lifted like every TV control.
 * [content] gets the text style for the key's state and whether it has focus (an icon key draws its active glyph).
 */
@Composable
private fun Key(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (style: TextStyle, focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val style = VelvetTheme.typography.pill.copy(color = if (focused) VelvetColors.onAction else VelvetColors.fg2)
    TvLiftSurface(
        onClick = onClick,
        shape = KeyShape,
        modifier = modifier.height(38.dp).onFocusChanged { focused = it.isFocused || it.hasFocus },
    ) {
        Box(
            Modifier.fillMaxSize().background(if (focused) VelvetColors.action else Color.Transparent, KeyShape),
            contentAlignment = Alignment.Center,
        ) {
            content(style, focused)
        }
    }
}

@Composable
private fun Results(state: SearchUiState, actions: SearchActions, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier.fillMaxSize().testTag("search:results"),
        contentPadding = PaddingValues(bottom = VelvetSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.lg),
    ) {
        when (val content = state.content) {
            SearchContent.Idle -> recents(state.recent, actions)
            SearchContent.Searching -> item(key = "skeleton") { SkeletonRow() }
            is SearchContent.Empty ->
                item(key = "empty") {
                    Column(Modifier.testTag("search:empty")) {
                        PageMessage(
                            stringResource(R.string.search_empty_title),
                            stringResource(R.string.search_empty_body, state.query.trim()),
                            Modifier.width(VelvetSpacing.tvReadableWidth),
                        )
                        ResultNotes(content.lines, content.missed, Modifier.padding(top = VelvetSpacing.lg)) {
                            TvMissedNote(content.missed, actions::onRetryMissed)
                        }
                    }
                }
            is SearchContent.Found -> {
                titlesRow("movies", R.string.search_movies, R.string.search_none_movies, content.movies, actions)
                titlesRow("series", R.string.search_series, R.string.search_none_series, content.series, actions)
                item(key = "notes") {
                    ResultNotes(content.lines, content.missed) { TvMissedNote(content.missed, actions::onRetryMissed) }
                }
            }
        }
    }
}

/** What did not answer, and OK on Try again asks only that again; the button is busy while it does. */
@Composable
private fun TvMissedNote(missed: Missed, onRetry: () -> Unit) {
    if (missed.catalogs.isEmpty()) return
    Column(Modifier.testTag("search:missed"), verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        Note(missed.sentence(), warn = true)
        TvButton(
            stringResource(if (missed.retrying) R.string.search_trying_again else R.string.search_try_again),
            { if (!missed.retrying) onRetry() },
            Modifier.testTag("search:retry"),
            busy = missed.retrying,
        )
    }
}

@Composable
private fun SkeletonRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
        repeat(SKELETONS) {
            PosterSkeleton(Modifier.width(PosterWidth))
        }
    }
}

private fun LazyListScope.titlesRow(
    key: String,
    heading: Int,
    none: Int,
    titles: ImmutableList<MetaPreview>,
    actions: SearchActions,
) {
    item(key = "$key-header") {
        BasicText(stringResource(heading), style = VelvetTheme.typography.sectionTitle)
    }
    item(key = key) {
        if (titles.isEmpty()) {
            BasicText(stringResource(none), style = VelvetTheme.typography.meta.copy(color = VelvetColors.fg3))
        } else {
            LazyRow(
                contentPadding = PaddingValues(vertical = VelvetSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md + 2.dp),
                modifier = Modifier.testTag("search:row:$key"),
            ) {
                items(titles, key = { it.id }) { title ->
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
    if (recent.isEmpty()) {
        item(key = "hint") {
            PageMessage(
                stringResource(R.string.search_hint_title),
                stringResource(R.string.search_hint_body),
                Modifier.width(VelvetSpacing.tvReadableWidth).testTag("search:hint"),
            )
        }
        return
    }
    item(key = "recent-header") {
        BasicText(stringResource(R.string.search_recent), style = VelvetTheme.typography.sectionTitle)
    }
    items(recent, key = { "recent/$it" }) { text ->
        TvListRow(
            onClick = { actions.onRecent(text) },
            modifier = Modifier.fillMaxWidth().testTag("search:recent:$text"),
            onLongClick = { actions.onForgetRecent(text) },
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VelvetIcon(VelvetGlyph.Clock, null, Modifier.size(18.dp), tint = VelvetColors.fg3)
                BasicText(text, style = VelvetTheme.typography.cardTitle)
            }
        }
    }
    item(key = "clear-recent") {
        TvListRow(onClick = actions::onClearRecent, Modifier.testTag("search:clear-recent")) {
            BasicText(
                stringResource(R.string.search_clear_recent),
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                style = VelvetTheme.typography.facts,
            )
        }
    }
}
