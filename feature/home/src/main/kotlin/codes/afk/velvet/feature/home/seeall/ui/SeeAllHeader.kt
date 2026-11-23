package codes.afk.velvet.feature.home.seeall.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.ChoiceChip
import codes.afk.velvet.core.designsystem.phone.rememberPillFill
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.designsystem.theme.mockHeight
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.seeall.SeeAllActions
import codes.afk.velvet.feature.home.seeall.SeeAllUiState

// `.ptl.below`: the title 58 dp under the status bar (the mock's 92 under its 34 dp bar). `.meta2`: 6 dp under it.
// `.chiprow`: 14 dp under that, 8 dp between chips. `.grid3s`: the posters 16 dp under the chips.
private val HeadingTop = 58.dp
private val MetaTop = 6.dp

/** The catalog's add-on under its name: a 14 sp line of 18. */
private val SourceLine = 18.dp
private val ChipsTop = 14.dp
private val ChipGap = 8.dp
private val GridTop = 16.dp
private const val TITLE_LINES = 2

/** The catalog's name, its add-on, and its genres as chips of frost over [stage]. */
@Composable
internal fun SeeAllHeader(
    state: SeeAllUiState,
    actions: SeeAllActions,
    stage: Backdrop,
    modifier: Modifier = Modifier,
) {
    val typography = VelvetTheme.typography
    Column(modifier.fillMaxWidth()) {
        BasicText(
            state.heading,
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = HeadingTop)
                .pagePart(0, wordsOnly = true)
                .testTag("seeall:heading")
                .cssLineBox(typography.pageHeading),
            style = typography.pageHeading,
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.source.isNotEmpty()) {
            BasicText(
                state.source,
                Modifier.mockHeight(MetaTop + SourceLine).padding(top = MetaTop).pagePart(1, wordsOnly = true),
                style = typography.detail.copy(color = VelvetColors.fg3),
            )
        }
        if (state.genres.isNotEmpty()) GenreChips(state, actions, stage, Modifier.pagePart(2))
        Spacer(Modifier.height(GridTop))
    }
}

/** "All" (unless the catalog is listed only by genre), then each genre: the chosen one in Bone. */
@Composable
private fun GenreChips(state: SeeAllUiState, actions: SeeAllActions, stage: Backdrop, modifier: Modifier = Modifier) {
    val fill = rememberPillFill()
    val all = stringResource(R.string.see_all_all)
    LazyRow(
        modifier.padding(top = ChipsTop).fullBleed().testTag("seeall:genres"),
        contentPadding = PaddingValues(horizontal = Gutter),
        horizontalArrangement = Arrangement.spacedBy(ChipGap),
    ) {
        if (!state.genreRequired) {
            item(key = "all", contentType = "chip") {
                ChoiceChip(
                    all,
                    state.genre == null,
                    { actions.onSelectGenre(null) },
                    stage,
                    Modifier.testTag("seeall:genre:all"),
                    fill,
                )
            }
        }
        items(state.genres, key = { it }, contentType = { "chip" }) { genre ->
            ChoiceChip(
                genre,
                state.genre == genre,
                { actions.onSelectGenre(genre) },
                stage,
                Modifier.testTag("seeall:genre:$genre"),
                fill,
            )
        }
    }
}

/** Past the grid's gutters to the screen's edges: the chips scroll from one edge to the other, as the mock's do. */
private fun Modifier.fullBleed(): Modifier = layout { measurable, constraints ->
    val gutters = Gutter.roundToPx() * 2
    val row = measurable.measure(constraints.copy(minWidth = 0, maxWidth = constraints.maxWidth + gutters))
    layout(constraints.maxWidth, row.height) { row.place(-gutters / 2, 0) }
}
