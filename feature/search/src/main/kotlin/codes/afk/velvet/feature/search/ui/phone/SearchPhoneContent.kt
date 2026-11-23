package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.phone.GlassChip
import codes.afk.velvet.core.designsystem.phone.Placeholder
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.search.AddonLineStatus
import codes.afk.velvet.feature.search.BrowseTile
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.ui.AddonNotes
import kotlinx.collections.immutable.ImmutableList

// `.sub2`: 26 dp above a heading and its link, on one baseline; `.chips`: 12 dp under it, 8 dp apart each way.
private val SubTop = 26.dp
private val ChipsTop = 12.dp
private val ChipGap = 8.dp

// `.nores`: 30 dp above, 20 dp in; its words 8 dp under its title.
private val NoticeTop = 30.dp
private val NoticeSide = 20.dp
private val NoticeGap = 8.dp
private val NotesTop = 16.dp

// What stands where the answer will land: the top result's poster and three lines of words beside it, then a heading
// and three posters, where `.topres`, `.sec` and `.rail` put them.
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

/**
 * With nothing typed: the recent searches, then the genres to browse; either alone when the other is empty, and what to
 * type when both are.
 */
@Composable
internal fun NothingTyped(
    recent: ImmutableList<String>,
    browse: ImmutableList<BrowseTile>,
    actions: SearchActions,
    stage: Backdrop,
) {
    if (recent.isEmpty() && browse.isEmpty()) {
        Notice(
            stringResource(R.string.search_hint_title),
            stringResource(R.string.search_hint_body),
            Modifier.testTag("search:hint"),
        )
        return
    }
    Column {
        if (recent.isNotEmpty()) Recents(recent, actions, stage)
        if (browse.isNotEmpty()) BrowseGenres(browse, actions)
    }
}

/** The recent searches as chips, "Clear" beside their heading. A chip held is forgotten. */
@Composable
private fun Recents(recent: ImmutableList<String>, actions: SearchActions, stage: Backdrop) {
    val typography = VelvetTheme.typography
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = Gutter, end = Gutter, top = SubTop),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BasicText(
                stringResource(R.string.search_recent_short),
                Modifier.alignByBaseline(),
                style = typography.subheading,
            )
            BasicText(
                stringResource(R.string.search_clear_recent),
                Modifier.alignByBaseline().pressable(actions::onClearRecent).testTag("search:clear-recent"),
                style = typography.seeAll,
            )
        }
        Chips(recent, RemixIcon.History, actions::onRecent, actions::onForgetRecent, stage, "search:recent:")
    }
}

/** Chips of frost that wrap, 8 dp apart each way: recent searches, or what was probably meant. */
@Composable
private fun Chips(
    texts: ImmutableList<String>,
    icon: RemixIcon,
    onClick: (String) -> Unit,
    onLongClick: ((String) -> Unit)?,
    stage: Backdrop,
    tag: String,
) {
    FlowRow(
        Modifier.padding(start = Gutter, end = Gutter, top = ChipsTop),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
        verticalArrangement = Arrangement.spacedBy(ChipGap),
    ) {
        texts.forEach { text ->
            GlassChip(
                text,
                icon,
                { onClick(text) },
                stage,
                Modifier.testTag("$tag$text"),
                onLongClick = onLongClick?.let { { it(text) } },
            )
        }
    }
}

/** While the add-ons are asked: still blocks where the top result and the first row will land. */
@Composable
internal fun Searching() {
    Column(Modifier.padding(horizontal = Gutter).testTag("search:searching")) {
        Row(Modifier.padding(top = BlockTop), verticalAlignment = Alignment.Bottom) {
            Placeholder(Modifier.size(PosterBlock), VelvetShapes.art)
            Column(Modifier.padding(start = WordsGap), verticalArrangement = Arrangement.spacedBy(LinesGap)) {
                Placeholder(Modifier.size(KickerBlock))
                Placeholder(Modifier.size(TitleBlock))
                Placeholder(Modifier.size(MetaBlock))
            }
        }
        Placeholder(Modifier.padding(top = SectionBlockTop).size(HeadingBlock))
        Row(Modifier.padding(top = RailBlockTop), horizontalArrangement = Arrangement.spacedBy(RailGap)) {
            repeat(RAIL_BLOCKS) { Placeholder(Modifier.size(RailPosterBlock), VelvetShapes.art) }
        }
    }
}

private const val RAIL_BLOCKS = 3

/**
 * Nothing matched: whom Velvet asked and what to try, then "Did you mean" and the alternatives as chips when there are
 * any. Add-ons that could not help say so under it.
 */
@Composable
internal fun NothingFound(query: String, content: SearchContent.Empty, actions: SearchActions, stage: Backdrop) {
    val asked = content.lines.filter { it.status != AddonLineStatus.CannotSearch }.map { it.addonName }
    val body =
        if (asked.isEmpty()) stringResource(R.string.search_nothing_try)
        else stringResource(R.string.search_nothing_asked, asked.spoken(stringResource(R.string.search_and)))
    Column(Modifier.testTag("search:empty")) {
        Notice(stringResource(R.string.search_nothing_for, query.trim()), body)
        if (content.suggestions.isNotEmpty()) {
            BasicText(
                stringResource(R.string.search_did_you_mean),
                Modifier.padding(start = Gutter, top = SubTop),
                style = VelvetTheme.typography.subheading,
            )
            Chips(content.suggestions, RemixIcon.Search, actions::onSuggestion, null, stage, "search:suggestion:")
        }
        AddonNotes(content.lines, Modifier.padding(start = NoticeSide, end = NoticeSide, top = NotesTop))
    }
}

/** A title and a paragraph, as `.nores` says nothing was found. */
@Composable
private fun Notice(title: String, body: String, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(
        modifier.padding(start = NoticeSide, end = NoticeSide, top = NoticeTop),
        verticalArrangement = Arrangement.spacedBy(NoticeGap),
    ) {
        BasicText(title, style = typography.noticeTitle)
        BasicText(body, style = typography.paragraph)
    }
}

/** "AIOStreams", "AIOStreams and Cinemeta", "AIOStreams, Cinemeta and OpenSubtitles". Pure. */
internal fun List<String>.spoken(and: String): String =
    when (size) {
        0 -> ""
        1 -> first()
        else -> dropLast(1).joinToString(", ") + and + last()
    }
