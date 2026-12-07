package codes.afk.velvet.feature.home.seeall.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetChoice
import codes.afk.velvet.core.designsystem.component.SheetChoices
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.home.R
import codes.afk.velvet.feature.home.seeall.SeeAllActions
import codes.afk.velvet.feature.home.seeall.SeeAllUiState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// The catalog's add-on 6 dp under its name; the genres 14 dp under that; the titles 16 dp under the genres. The genres'
// pill is 36 tall, 14 dp before its word, 4 dp to a 16 dp down glyph, 11 dp after it.
private val SourceTop = 6.dp
private val GenresTop = 14.dp
private val GridTop = 16.dp
private val PillHeight = 36.dp
private val PillStart = 14.dp
private val PillGap = 4.dp
private val PillGlyph = 16.dp
private val PillEnd = 11.dp
private const val TITLE_LINES = 2

/** The whole catalog among its genres: no genre can be named with nothing. */
private const val ALL_GENRES = ""

/** What the genres' sheet is, so a test can tell it is up. */
internal const val GENRES_SHEET = "seeall:genres-sheet"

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
 * The genres' picker: the chosen genre ("All genres" unless the catalog is listed only by genre) and a down glyph, on
 * Hanji's secondary fill. A tap raises the sheet with every genre, the chosen one ticked; choosing one lowers it and
 * shows that genre. It is never a row of chips that scrolls.
 */
@Composable
private fun Genres(state: SeeAllUiState, actions: SeeAllActions, modifier: Modifier = Modifier) {
    val all = stringResource(R.string.see_all_all_genres)
    val title = stringResource(R.string.see_all_genres)
    val genres: ImmutableList<Pair<String, String>> =
        remember(state.genres, state.genreRequired, all) {
            val each = state.genres.map { it to it }
            (if (state.genreRequired) each else listOf(ALL_GENRES to all) + each).toImmutableList()
        }
    val chosen = state.genre ?: ALL_GENRES
    val label = genres.firstOrNull { it.first == chosen }?.second ?: title
    val sheet = LocalSheet.current
    val choose = rememberUpdatedState<(String?) -> Unit>(actions::onSelectGenre)
    val open = {
        val choices =
            genres
                .map { (key, name) ->
                    SheetChoice(name, onClick = { choose.value(key.ifEmpty { null }) }, selected = key == chosen)
                }
                .toImmutableList()
        sheet?.show(SheetContent(head = { SheetTitle(title) }, body = { SheetChoices(choices) }, tag = GENRES_SHEET))
        Unit
    }
    GenrePill(label, "$title, $label", open, modifier)
}

/** The picker's pill: [label] and a down glyph on the ink at 8 %. */
@Composable
private fun GenrePill(label: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Row(
        modifier
            .pressable(onClick, scale = PressScale.CONTROL, role = Role.DropdownList, contentDescription = description)
            .heightIn(min = PillHeight)
            .drawBehind { drawRoundRect(colors.secondary, cornerRadius = CornerRadius(size.height / 2f)) }
            .padding(start = PillStart, end = PillEnd)
            .testTag("seeall:genres"),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(
            label,
            Modifier.weight(1f, fill = false),
            style = VelvetTheme.type.segment,
            color = { colors.fg },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        VelvetIcon(VelvetGlyph.ChevronDown, null, Modifier.size(PillGlyph), tint = colors.fgDim)
    }
}
