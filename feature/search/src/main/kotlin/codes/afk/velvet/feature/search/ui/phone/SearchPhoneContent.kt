package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.phone.Chip
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.search.AddonLineStatus
import codes.afk.velvet.feature.search.BrowseTile
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.SearchUiState
import codes.afk.velvet.feature.search.ui.MissedNote
import codes.afk.velvet.feature.search.ui.ResultNotes
import codes.afk.velvet.feature.search.ui.spoken
import kotlinx.collections.immutable.ImmutableList

// A heading 26 dp under the field, its "Clear" on its baseline; the chips 12 dp under it, 8 dp apart side by side. A
// chip is drawn 32 tall and laid out 48 for the thumb: the lines of chips meet, 16 dp apart where they are drawn, and
// the first line starts 8 dp higher than it is drawn.
private val SubTop = 26.dp
private val ChipBleed = 8.dp
private val ChipsTop = 12.dp - ChipBleed
private val ChipGap = 8.dp
private val SuggestionLabelGap = 4.dp

/** A page with one message holds it in this share of the screen's height, under the field. */
private const val MESSAGE_SHARE = .62f

// What stands where the answer will land: the top result's picture and three lines of words beside it, then a heading
// and three posters, where the found page puts them.
private val BlockTop = 16.dp
private val PosterBlock = DpSize(104.dp, 156.dp)
private val WordsGap = 14.dp
private val LinesGap = 10.dp
private val KickerBlock = DpSize(90.dp, 11.dp)
private val TitleBlock = DpSize(170.dp, 22.dp)
private val MetaBlock = DpSize(130.dp, 14.dp)
private val SectionBlockTop = 32.dp
private val HeadingBlock = DpSize(120.dp, 22.dp)
private val RailBlockTop = 14.dp
private val RailGap = 12.dp
private val RailPosterBlock = DpSize(128.dp, 192.dp)
private const val RAIL_BLOCKS = 3
private val NotesTop = 16.dp

/** What the page shows under the field, as items of its lazy list. */
internal fun LazyListScope.content(
    state: SearchUiState,
    actions: SearchActions,
    arrived: Boolean,
    shown: Shown,
    onShow: (Shown) -> Unit,
) {
    when (val content = state.content) {
        SearchContent.Idle -> nothingTyped(state.recent, state.browse, actions)
        SearchContent.Searching -> item(key = "searching", contentType = "searching") { Searching() }
        is SearchContent.Empty -> nothingFound(state.query, content, actions, arrived)
        is SearchContent.Found -> found(content, actions, arrived, shown, onShow)
    }
}

/**
 * With nothing typed: the recent searches, then the genres to browse; either alone when the other is empty, and what to
 * type when both are.
 */
private fun LazyListScope.nothingTyped(
    recent: ImmutableList<String>,
    browse: ImmutableList<BrowseTile>,
    actions: SearchActions,
) {
    if (recent.isEmpty() && browse.isEmpty()) {
        item(key = "hint", contentType = "message") {
            EmptyState(
                VelvetGlyph.Search,
                stringResource(R.string.search_hint_title),
                stringResource(R.string.search_hint_body),
                Modifier.fillParentMaxHeight(MESSAGE_SHARE).testTag("search:hint"),
            )
        }
        return
    }
    if (recent.isNotEmpty()) item(key = "recent", contentType = "recent") { Recents(recent, actions) }
    if (browse.isNotEmpty()) item(key = "browse", contentType = "browse") { BrowseGenres(browse, actions) }
}

/** The recent searches as chips, "Clear" beside their heading. A chip held is forgotten. */
@Composable
private fun Recents(recent: ImmutableList<String>, actions: SearchActions) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = SubTop),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                stringResource(R.string.search_recent_short),
                Modifier.alignByBaseline(),
                style = type.heading,
                color = { colors.fg },
            )
            BasicText(
                stringResource(R.string.search_clear_recent),
                Modifier.alignByBaseline().pressable(actions::onClearRecent).testTag("search:clear-recent"),
                style = type.action,
                color = { colors.accentText },
            )
        }
        Chips(
            recent,
            VelvetGlyph.History,
            actions::onRecent,
            actions::onForgetRecent,
            "search:recent:",
            Modifier.padding(start = Gutter, end = Gutter, top = ChipsTop),
        )
    }
}

/** Chips that wrap, 8 dp apart side by side, their thumbs' targets meeting between the lines. */
@Composable
private fun Chips(
    texts: ImmutableList<String>,
    icon: VelvetGlyph,
    onClick: (String) -> Unit,
    onLongClick: ((String) -> Unit)?,
    tag: String,
    modifier: Modifier = Modifier,
    centred: Boolean = false,
) {
    FlowRow(
        modifier,
        horizontalArrangement =
            if (centred) Arrangement.spacedBy(ChipGap, Alignment.CenterHorizontally) else Arrangement.spacedBy(ChipGap),
    ) {
        texts.forEach { text ->
            Chip(
                text,
                { onClick(text) },
                Modifier.testTag("$tag$text"),
                icon = icon,
                onLongClick = onLongClick?.let { { it(text) } },
            )
        }
    }
}

/** While the add-ons are asked: still blocks where the top result and the first row will land. */
@Composable
private fun Searching() {
    Column(Modifier.padding(horizontal = Gutter).testTag("search:searching")) {
        Row(Modifier.padding(top = BlockTop), verticalAlignment = Alignment.Bottom) {
            Placeholder(Modifier.size(PosterBlock), VelvetShapes.sm)
            Column(Modifier.padding(start = WordsGap), verticalArrangement = Arrangement.spacedBy(LinesGap)) {
                Placeholder(Modifier.size(KickerBlock))
                Placeholder(Modifier.size(TitleBlock))
                Placeholder(Modifier.size(MetaBlock))
            }
        }
        Placeholder(Modifier.padding(top = SectionBlockTop).size(HeadingBlock))
        Row(Modifier.padding(top = RailBlockTop), horizontalArrangement = Arrangement.spacedBy(RailGap)) {
            repeat(RAIL_BLOCKS) { Placeholder(Modifier.size(RailPosterBlock), VelvetShapes.sm) }
        }
    }
}

/**
 * Nothing matched: whom Velvet asked and what to try, and what was probably meant as chips when there is anything.
 * Add-ons that could not help say so under it.
 */
private fun LazyListScope.nothingFound(
    query: String,
    content: SearchContent.Empty,
    actions: SearchActions,
    arrived: Boolean,
) {
    item(key = "empty", contentType = "message") {
        val asked = content.lines.filter { it.status != AddonLineStatus.CannotSearch }.map { it.addonName }
        val body =
            if (asked.isEmpty()) stringResource(R.string.search_nothing_try)
            else stringResource(R.string.search_nothing_asked, asked.spoken(stringResource(R.string.search_and)))
        val suggestions = content.suggestions
        EmptyState(
            VelvetGlyph.Search,
            stringResource(R.string.search_nothing_for, query.trim()),
            body,
            Modifier.fillParentMaxHeight(MESSAGE_SHARE).arrival(arrived).testTag("search:empty"),
            action = if (suggestions.isEmpty()) null else ({ DidYouMean(suggestions, actions) }),
        )
    }
    item(key = "notes", contentType = "notes") {
        ResultNotes(content.lines, content.missed, Modifier.padding(start = Gutter, end = Gutter, top = NotesTop)) {
            MissedNote(content.missed, actions::onRetryMissed)
        }
    }
}

/** "Did you mean" over what was probably meant, as chips; choosing one searches for it. */
@Composable
private fun DidYouMean(suggestions: ImmutableList<String>, actions: SearchActions) {
    val colors = VelvetTheme.colors
    val label = stringResource(R.string.search_did_you_mean)
    val words = remember(label) { label.uppercase() }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            words,
            Modifier.padding(bottom = SuggestionLabelGap),
            style = VelvetTheme.type.groupLabel,
            color = { colors.fgDim },
        )
        Chips(suggestions, VelvetGlyph.Search, actions::onQueryChange, null, "search:suggestion:", centred = true)
    }
}
