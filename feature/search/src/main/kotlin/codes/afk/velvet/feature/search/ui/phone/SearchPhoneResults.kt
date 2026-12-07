package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import codes.afk.velvet.core.designsystem.component.SectionHeader
import codes.afk.velvet.core.designsystem.component.SectionHeadingLine
import codes.afk.velvet.core.designsystem.focus.CardKind
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.GlassCircleButton
import codes.afk.velvet.core.designsystem.phone.GlassSegments
import codes.afk.velvet.core.designsystem.phone.PlayPill
import codes.afk.velvet.core.designsystem.phone.PlayPillSize
import codes.afk.velvet.core.designsystem.phone.Segment
import codes.afk.velvet.core.designsystem.phone.SegmentsSurface
import codes.afk.velvet.core.designsystem.phone.phoneCardHeight
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.designsystem.theme.mockHeight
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

// `.bar2`: 14 dp under the field, the choice at the left and the count at the right.
private val BarTop = 14.dp

/** The least space between the choice and the count, which shortens before the choice does. */
private val BarGap = 12.dp

// `.topres`: 16 dp under the bar; a 104 x 156 tile, 14 dp to the words; the title 6 dp under the kicker and the meta
// 6 under that; the buttons 12 dp under the meta, 10 apart.
private val TopTop = 16.dp
private val TopGap = 14.dp
private val TopLineGap = 6.dp
private val RatingGap = 3.dp
private val MetaGap = 5.dp
private val RatingGlyph = 13.dp
private const val TITLE_LINES = 2

private val ActionsTop = 12.dp
private val ActionsGap = 10.dp
private val ResultCircle = 42.dp
private val ResultGlyph = 20.dp

// `.sec` and `.rail`: 32 dp above a heading, 14 dp from it to the posters, 16 dp gutters, 12 dp between posters.
private val SectionTop = 32.dp
private val RailTop = 14.dp
private val RailGap = 12.dp
private val NotesTop = 24.dp
private const val POSTER_TYPE = "poster"

/** Which of the results show: the choice of the segmented control. */
private enum class Shown(val type: ContentType?) {
    All(null),
    Movies(ContentType.Movie),
    Series(ContentType.Series),
}

/**
 * What was found: the choice of All, Movies or Series with the count, the top result, then a row for the movies and one
 * for the series. The choice is the viewer's for this page only, kept across a rotation.
 */
@Composable
internal fun Found(content: SearchContent.Found, actions: SearchActions, stage: Backdrop) {
    var shown by rememberSaveable { mutableIntStateOf(Shown.All.ordinal) }
    val choice = Shown.entries[shown]
    Column {
        Bar(content.count, shown, { shown = it }, stage)
        content.top
            ?.takeIf { choice.type == null || it.title.type == choice.type }
            ?.let { TopResultBlock(it, actions, stage) }
        if (choice != Shown.Series) {
            Section("movies", R.string.search_movies, R.string.search_none_movies, content.movies, choice, actions)
        }
        if (choice != Shown.Movies) {
            Section("series", R.string.search_series, R.string.search_none_series, content.series, choice, actions)
        }
        ResultNotes(content.lines, content.missed, Modifier.padding(start = Gutter, end = Gutter, top = NotesTop)) {
            MissedNote(content.missed, actions::onRetryMissed)
        }
    }
}

@Composable
private fun Bar(count: Int, shown: Int, onShow: (Int) -> Unit, stage: Backdrop) {
    val all = stringResource(R.string.search_filter_all)
    val movies = stringResource(R.string.search_movies)
    val series = stringResource(R.string.search_series)
    val choices =
        remember(all, movies, series) {
            persistentListOf(
                Segment(Shown.All.name, all),
                Segment(Shown.Movies.name, movies),
                Segment(Shown.Series.name, series),
            )
        }
    Row(
        Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = BarTop),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The choice is always segments: it has the room it needs first, and the count shortens at large font sizes.
        GlassSegments(
            choices,
            Shown.entries[shown].name,
            { onShow(Shown.valueOf(it).ordinal) },
            SegmentsSurface.OnPage(stage),
            stringResource(R.string.search_show),
            Modifier.testTag("search:filter"),
        )
        BasicText(
            pluralStringResource(R.plurals.search_results, count, count),
            Modifier.padding(start = BarGap).weight(1f, fill = false),
            style = VelvetTheme.typography.detail,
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
private fun TopResultBlock(top: TopResult, actions: SearchActions, stage: Backdrop) {
    val title = top.title
    Row(
        Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = TopTop).testTag("search:top-result"),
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
                style = VelvetTheme.typography.eyebrow,
            )
            BasicText(
                title.name,
                Modifier.padding(top = TopLineGap).cssLineBox(VelvetTheme.typography.resultTitle),
                style = VelvetTheme.typography.resultTitle,
                maxLines = TITLE_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            MetaLine(title, top.runtime, Modifier.padding(top = TopLineGap))
            TopActions(top, actions, stage, Modifier.padding(top = ActionsTop))
        }
    }
}

/** "★ 8.4 · 2024 · 2 h 47 min", as much as is known. */
@Composable
private fun MetaLine(title: MetaPreview, runtime: String?, modifier: Modifier = Modifier) {
    val style = VelvetTheme.typography.detail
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
                VelvetIcon(VelvetGlyph.Star, null, Modifier.size(RatingGlyph), active = true, tint = VelvetColors.fg)
                BasicText(rating, style = style.copy(color = VelvetColors.fg, fontWeight = FontWeight.SemiBold))
            }
        }
        if (rest.isNotEmpty()) BasicText(if (rating != null) "· $rest" else rest, style = style, maxLines = 1)
    }
}

@Composable
private fun TopActions(top: TopResult, actions: SearchActions, stage: Backdrop, modifier: Modifier = Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ActionsGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayPill(
            stringResource(R.string.search_play),
            { actions.onPlay(top.title) },
            Modifier.testTag("search:play"),
            size = PlayPillSize.Result,
        )
        GlassCircleButton(
            if (top.onList) VelvetGlyph.Check else VelvetGlyph.Plus,
            stringResource(if (top.onList) R.string.search_remove_from_list else R.string.search_add_to_list),
            actions::onToggleTopList,
            stage,
            Modifier.testTag("search:my-list").semantics { toggleableState = ToggleableState(top.onList) },
            active = top.onList,
            popKey = top.onList,
            haptic = true,
            diameter = ResultCircle,
            glyph = ResultGlyph,
            // Left at its 42 dp: the actions stand on the poster's foot, so a 48 dp row would lift the whole block.
            touchTarget = ResultCircle,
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
    choice: Shown,
    actions: SearchActions,
) {
    if (titles.isEmpty() && choice == Shown.All) return
    Column(
        if (titles.isEmpty()) Modifier
        else Modifier.mockHeight(SectionTop + SectionHeadingLine + RailTop + CardKind.Poster.phoneCardHeight)
    ) {
        SectionHeader(stringResource(heading), Modifier.padding(start = Gutter, end = Gutter, top = SectionTop))
        if (titles.isEmpty()) {
            BasicText(
                stringResource(none),
                Modifier.padding(start = Gutter, top = RailTop),
                style = VelvetTheme.typography.note,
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
