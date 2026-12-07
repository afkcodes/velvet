package codes.afk.velvet.feature.search.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColorScheme
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvGlyphKey
import codes.afk.velvet.core.designsystem.tv.TvKey
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.core.ui.TvTopBar
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchUiState
import kotlinx.collections.immutable.ImmutableList

private val NavTop = 19.dp
private val PaneTop = 88.dp
private val KeyboardWidth = 300.dp
private val ResultsStart = 390.dp
private val KeyboardGap = 14.dp
private val KeyGap = 6.dp
private val KeyHeight = 38.dp
private const val KEY_COLUMNS = 6

// The query's bar: Hanji's search field (`.hj-field.is-search`), 48 tall, 16 dp in, an 18 dp glyph 10 dp before the
// words; drawn, not typed into: the letters below write it.
private val QueryHeight = 48.dp
private val QueryStart = 16.dp
private val QueryGap = 10.dp
private val QueryGlyph = 18.dp
private val Hairline = 1.dp

private val Letters: List<String> = ('a'..'z').map { it.toString() } + "1234567890".map { it.toString() }

/**
 * Search on TV, in Hanji: the query and a letter grid at the left, the results at the right, on the paper. A letter
 * adds to the query, space and delete are the last two keys. Focus starts on the first letter; Right goes to the
 * results, Left comes back, Up from the letters goes to the top bar and Down from the top bar returns to the letters.
 * With nothing typed the right side lists the recent searches.
 */
@Composable
internal fun SearchTvScreen(
    state: SearchUiState,
    destinations: ImmutableList<TopDestination>,
    actions: SearchActions,
    onSelect: (TopDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Tv) {
        val nav = remember { FocusRequester() }
        val firstKey = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            withFrameNanos {}
            firstKey.requestFocus()
        }
        Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:search")) {
            Keyboard(state.query, actions, firstKey, nav, Modifier.padding(start = VelvetSpacing.tvEdge, top = PaneTop))
            TvResults(
                state,
                actions,
                Modifier.padding(start = ResultsStart, top = PaneTop, end = VelvetSpacing.tvEdge),
            )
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
    Column(modifier.width(KeyboardWidth), verticalArrangement = Arrangement.spacedBy(KeyboardGap)) {
        QueryBar(query)
        Column(Modifier.testTag("search:keys"), verticalArrangement = Arrangement.spacedBy(KeyGap)) {
            Letters.chunked(KEY_COLUMNS).forEachIndexed { row, letters ->
                // Up from the first row goes to the page in the top bar; Up from the others moves up a row.
                val up =
                    if (row == 0) Modifier.onPreviewKeyEvent { event -> event.isUp() && nav.requestFocus() }
                    else Modifier
                Row(Modifier.fillMaxWidth().then(up), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                    letters.forEachIndexed { column, letter ->
                        val target = if (row == 0 && column == 0) Modifier.focusRequester(first) else Modifier
                        TvKey(
                            letter,
                            { actions.onQueryChange(query + letter) },
                            Modifier.weight(1f).height(KeyHeight).then(target).testTag("key:$letter"),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                TvKey(
                    stringResource(R.string.search_space),
                    { actions.onQueryChange("$query ") },
                    Modifier.weight(1f).height(KeyHeight).testTag("key:space"),
                )
                TvGlyphKey(
                    VelvetGlyph.Backspace,
                    stringResource(R.string.search_delete),
                    { actions.onQueryChange(query.dropLast(1)) },
                    Modifier.weight(1f).height(KeyHeight).testTag("key:delete"),
                )
            }
        }
    }
}

private fun KeyEvent.isUp(): Boolean = type == KeyEventType.KeyDown && key == Key.DirectionUp

/** What the letters have written, in Hanji's search field; the placeholder in the dim ink while it is empty. */
@Composable
private fun QueryBar(query: String) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(
        Modifier.fillMaxWidth().height(QueryHeight).fieldPill(colors).padding(start = QueryStart, end = QueryStart),
        horizontalArrangement = Arrangement.spacedBy(QueryGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Search, null, Modifier.size(QueryGlyph), tint = colors.fgDim)
        BasicText(
            query.ifEmpty { stringResource(R.string.search_placeholder) },
            Modifier.testTag("search:query"),
            style = if (query.isEmpty()) type.placeholder else type.field,
            color = { if (query.isEmpty()) colors.fgDim else colors.fg },
            maxLines = 1,
        )
    }
}

/** The field's pill: the first surface under a hairline. */
private fun Modifier.fieldPill(colors: VelvetColorScheme): Modifier = drawWithCache {
    val corner = CornerRadius(size.height / 2f)
    val half = Hairline.toPx() / 2f
    val stroke = Stroke(Hairline.toPx())
    onDrawBehind {
        drawRoundRect(colors.surface, cornerRadius = corner)
        drawRoundRect(
            colors.line,
            topLeft = Offset(half, half),
            size = Size(size.width - 2 * half, size.height - 2 * half),
            cornerRadius = CornerRadius(corner.x - half),
            style = stroke,
        )
    }
}
