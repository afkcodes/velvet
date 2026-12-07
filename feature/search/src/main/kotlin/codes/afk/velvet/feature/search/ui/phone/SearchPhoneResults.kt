package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.data.toSubject
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.hanji.SectionHeader
import codes.afk.velvet.core.designsystem.hanji.SegmentedChoice
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.PhoneArtTile
import codes.afk.velvet.core.ui.PhoneTopArtTile
import codes.afk.velvet.core.ui.year
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.TopResult
import codes.afk.velvet.feature.search.ui.MissedNote
import codes.afk.velvet.feature.search.ui.ResultNotes
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

// The choice and the count 14 dp under the field, at either end.
private val BarTop = 14.dp

/** The least space between the choice and the count, which shortens before the choice does. */
private val BarGap = 12.dp

// The top result 18 dp under the bar: a 104 x 156 tile, 14 dp to the words; the title 6 dp under the kicker and the
// meta 6 under that; the buttons 12 dp under the meta, 10 apart.
private val TopTop = 18.dp
private val TopGap = 14.dp
private val TopLineGap = 6.dp
private val RatingGap = 3.dp
private val MetaGap = 5.dp
private val RatingGlyph = 13.dp
private const val TITLE_LINES = 2
private val ActionsTop = 12.dp
private val ActionsGap = 10.dp
private val ResultGlyph = 20.dp

// A section 32 dp under what is above it, its row 14 dp under its heading, 12 dp between posters.
private val SectionTop = 32.dp
private val RailTop = 14.dp
private val RailGap = 12.dp
private val NotesTop = 24.dp
private const val POSTER_TYPE = "poster"

/** Which of the results show: the choice of the segmented control. */
internal enum class Shown(val type: ContentType?) {
    All(null),
    Movies(ContentType.Movie),
    Series(ContentType.Series),
}

/**
 * What was found: the choice of All, Movies or Series with the count, the top result, then a row for the movies and one
 * for the series, and what did not answer.
 */
internal fun LazyListScope.found(
    content: SearchContent.Found,
    actions: SearchActions,
    arrived: Boolean,
    shown: Shown,
    onShow: (Shown) -> Unit,
) {
    item(key = "bar", contentType = "bar") { Bar(content.count, shown, onShow) }
    content.top
        ?.takeIf { shown.type == null || it.title.type == shown.type }
        ?.let { top -> item(key = "top", contentType = "top") { TopResultBlock(top, actions, arrived) } }
    if (shown != Shown.Series) {
        item(key = "movies", contentType = "section") {
            Section("movies", R.string.search_movies, R.string.search_none_movies, content.movies, shown, actions)
        }
    }
    if (shown != Shown.Movies) {
        item(key = "series", contentType = "section") {
            Section("series", R.string.search_series, R.string.search_none_series, content.series, shown, actions)
        }
    }
    item(key = "notes", contentType = "notes") {
        ResultNotes(content.lines, content.missed, Modifier.padding(start = Gutter, end = Gutter, top = NotesTop)) {
            MissedNote(content.missed, actions::onRetryMissed)
        }
    }
}

@Composable
private fun Bar(count: Int, shown: Shown, onShow: (Shown) -> Unit) {
    val all = stringResource(R.string.search_filter_all)
    val movies = stringResource(R.string.search_movies)
    val series = stringResource(R.string.search_series)
    val choices = remember(all, movies, series) { persistentListOf(all, movies, series) }
    val colors = VelvetTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = BarTop),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The choice has the room it needs first; the count shortens at large font sizes.
        SegmentedChoice(
            choices,
            shown.ordinal,
            { onShow(Shown.entries[it]) },
            Modifier.testTag("search:filter"),
        )
        BasicText(
            pluralStringResource(R.plurals.search_results, count, count),
            Modifier.padding(start = BarGap).weight(1f, fill = false),
            style = VelvetTheme.type.mono,
            color = { colors.fgDim },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The best match: its picture (its backdrop cut as its title page's hero cuts it), what it is, its name, rating, year
 * and length, then Play and My List.
 */
@Composable
private fun TopResultBlock(top: TopResult, actions: SearchActions, arrived: Boolean) {
    val title = top.title
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Row(
        Modifier.fillMaxWidth()
            .padding(start = Gutter, end = Gutter, top = TopTop)
            .arrival(arrived)
            .testTag("search:top-result"),
        horizontalArrangement = Arrangement.spacedBy(TopGap),
        verticalAlignment = Alignment.Bottom,
    ) {
        PhoneTopArtTile(
            title,
            { actions.onOpen(title) },
            { actions.onLongPress(title.toSubject()) },
            Modifier.testTag("search:top"),
        )
        Column(Modifier.weight(1f)) {
            BasicText(
                stringResource(R.string.search_top_kind, stringResource(title.kind())).uppercase(),
                style = type.eyebrow,
                color = { colors.fgDim },
            )
            BasicText(
                title.name,
                Modifier.padding(top = TopLineGap).cssLineBox(type.title),
                style = type.title,
                color = { colors.fg },
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            MetaLine(title, top.runtime, Modifier.padding(top = TopLineGap))
            TopActions(top, actions, Modifier.padding(top = ActionsTop))
        }
    }
}

/** "★ 8.4 · 2024 · 2 h 47 min", as much as is known. */
@Composable
private fun MetaLine(title: MetaPreview, runtime: String?, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val style = VelvetTheme.type.meta
    val strong = remember(style) { style.copy(fontWeight = FontWeight.SemiBold) }
    val rating = title.imdbRating?.let { String.format(Locale.US, "%.1f", it) }
    val rest = listOfNotNull(title.year, runtime).joinToString(" · ")
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(MetaGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rating != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(RatingGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VelvetIcon(VelvetGlyph.Star, null, Modifier.size(RatingGlyph), active = true, tint = colors.fg)
                BasicText(rating, style = strong, color = { colors.fg })
            }
        }
        if (rest.isNotEmpty()) {
            BasicText(if (rating != null) "· $rest" else rest, style = style, color = { colors.fgDim }, maxLines = 1)
        }
    }
}

/**
 * Play, Hanji's ink button, and My List, a secondary circle as tall, its glyph solid while the title is on the list.
 */
@Composable
private fun TopActions(top: TopResult, actions: SearchActions, modifier: Modifier = Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ActionsGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PillButton(
            stringResource(R.string.search_play),
            { actions.onPlay(top.title) },
            Modifier.testTag("search:play"),
            kind = ButtonKind.Primary,
            icon = VelvetGlyph.Play,
            haptic = true,
        )
        CircleButton(
            if (top.onList) VelvetGlyph.Check else VelvetGlyph.Plus,
            stringResource(if (top.onList) R.string.search_remove_from_list else R.string.search_add_to_list),
            actions::onToggleTopList,
            Modifier.testTag("search:my-list").semantics { toggleableState = ToggleableState(top.onList) },
            kind = ButtonKind.Secondary,
            glyph = ResultGlyph,
            active = top.onList,
            haptic = true,
        )
    }
}

/** A heading and a row of posters, or a line saying none matched when the choice shows only this kind. */
@Composable
private fun Section(
    key: String,
    heading: Int,
    none: Int,
    titles: ImmutableList<MetaPreview>,
    shown: Shown,
    actions: SearchActions,
) {
    if (titles.isEmpty() && shown == Shown.All) return
    val colors = VelvetTheme.colors
    Column {
        SectionHeader(stringResource(heading), Modifier.padding(start = Gutter, end = Gutter, top = SectionTop))
        if (titles.isEmpty()) {
            BasicText(
                stringResource(none),
                Modifier.padding(start = Gutter, top = RailTop),
                style = VelvetTheme.type.sub,
                color = { colors.fgDim },
            )
        } else {
            Rail(key, titles, actions)
        }
    }
}

@Composable
private fun Rail(key: String, titles: ImmutableList<MetaPreview>, actions: SearchActions) {
    LazyRow(
        Modifier.padding(top = RailTop).testTag("search:$key"),
        contentPadding = PaddingValues(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(RailGap),
    ) {
        items(titles, key = { it.id }, contentType = { POSTER_TYPE }) { title ->
            PhoneArtTile(
                title,
                { actions.onOpen(title) },
                Modifier.testTag("search:result:${title.id}"),
                caption = title.year,
                onLongClick = { actions.onLongPress(title.toSubject()) },
            )
        }
    }
}

private fun MetaPreview.kind(): Int =
    if (type == ContentType.Series) R.string.search_kind_series else R.string.search_kind_movie
