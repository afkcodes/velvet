package codes.afk.velvet.feature.home.seeall.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.PickerPill
import codes.afk.velvet.core.designsystem.hanji.PickerSheet
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.seeall.SeeAllActions
import codes.afk.velvet.feature.home.seeall.SeeAllUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The catalog's add-on 6 dp under its name; the genres 14 dp under that; the titles 16 dp under the genres.
private val SourceTop = 6.dp
private val GenresTop = 14.dp
private val GridTop = 16.dp
private const val TITLE_LINES = 2

/** The catalog's name under the top bar, its add-on, and its genres as a picker. */
@Composable
internal fun SeeAllHeader(state: SeeAllUiState, actions: SeeAllActions, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(modifier.fillMaxWidth()) {
        BasicText(
            state.heading,
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = TitleUnderTopBar)
                .pagePart(0, wordsOnly = true)
                .testTag("seeall:heading")
                .cssLineBox(type.display),
            style = type.display,
            color = { colors.fg },
            maxLines = TITLE_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.source.isNotEmpty()) {
            BasicText(
                state.source,
                Modifier.padding(top = SourceTop).pagePart(1, wordsOnly = true),
                style = type.caption,
                color = { colors.fgDim },
            )
        }
        if (state.genres.isNotEmpty()) Genres(state, actions, Modifier.padding(top = GenresTop).pagePart(2))
        Spacer(Modifier.height(GridTop))
    }
}

/**
 * The genres' picker, Hanji's picker pill at the page's size: the chosen genre ("All genres" unless the catalog is
 * listed only by genre) and a down glyph. A tap raises the sheet with every genre, the chosen one ticked; choosing one
 * lowers it and shows that genre. A catalog's genres are many: it is always the picker, never segments or a row of
 * chips that scrolls.
 */
@Composable
private fun Genres(state: SeeAllUiState, actions: SeeAllActions, modifier: Modifier = Modifier) {
    val all = stringResource(R.string.see_all_all_genres)
    val title = stringResource(R.string.see_all_genres)
    // Each genre's key (none for the whole catalog) and its name.
    val genres: ImmutableList<Pair<String?, String>> =
        remember(state.genres, state.genreRequired, all) {
            val each = state.genres.map { it to it }
            (if (state.genreRequired) each else listOf(null to all) + each).toImmutableList()
        }
    val names = remember(genres) { genres.map { it.second }.toImmutableList() }
    val picker = remember(title) { PickerSheet(title) }
    PickerPill(
        names,
        chosen = genres.indexOfFirst { it.first == state.genre },
        onChoose = { actions.onSelectGenre(genres[it].first) },
        sheet = picker,
        modifier = modifier.testTag("seeall:genres"),
    )
}
