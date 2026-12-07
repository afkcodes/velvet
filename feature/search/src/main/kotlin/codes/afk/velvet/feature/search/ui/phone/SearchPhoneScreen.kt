package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.FieldClear
import codes.afk.velvet.core.designsystem.phone.PhoneTextField
import codes.afk.velvet.core.designsystem.phone.StatusBarGround
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.ui.CardMenuSheet
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.SearchUiState

/** The page's gutter: Hanji's, 20 dp. */
internal val Gutter = VelvetSpacing.gutter

/** A tab's root title stands 18 dp under the status bar; the field 14 dp under the title. */
private val HeadingTop = 18.dp
private val FieldTop = 14.dp

/**
 * Search on the phone, in Hanji: the page's title and its search field, then what the field has found, on the paper.
 * With nothing typed it offers the recent searches as chips and the genres to browse; while the add-ons are asked it
 * holds still blocks where the answer will land; found, it shows the top result (its picture, rating, year and length,
 * Play and My List) and the movies and the series as rows; with nothing found it says whom it asked and offers what was
 * probably meant. The page is a lazy list under the app's tab bar, with the paper behind the status bar. A long press
 * on a poster raises its menu as the sheet ([CardMenuSheet]).
 */
@Composable
internal fun SearchPhoneScreen(state: SearchUiState, actions: SearchActions, modifier: Modifier = Modifier) {
    val arrived = rememberArrivedAfter(state.content == SearchContent.Searching)
    CardMenuSheet(state.menu, actions::onMenuAction, actions::onDismissMenu)
    VelvetTheme(FormFactor.Phone) {
        val field = rememberTextFieldState(state.query)
        SyncField(field, state.query, actions)
        // The choice of All, Movies or Series is the viewer's for these results only: a new search starts on All.
        val found = state.content is SearchContent.Found
        var shown by rememberSaveable(found) { mutableIntStateOf(Shown.All.ordinal) }
        Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:search")) {
            LazyColumn(Modifier.fillMaxSize().testTag("search:list")) {
                item(key = "title", contentType = "title") { Title() }
                item(key = "field", contentType = "field") { Field(field, actions) }
                content(state, actions, arrived, Shown.entries[shown]) { shown = it.ordinal }
                item(key = "end", contentType = "end") { Spacer(Modifier.height(tabBarClearance())) }
            }
            StatusBarGround()
        }
    }
}

@Composable
private fun Title() {
    val type = VelvetTheme.type
    val ink = VelvetTheme.colors.fg
    BasicText(
        stringResource(R.string.search_title),
        Modifier.windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = Gutter, end = Gutter, top = HeadingTop)
            .cssLineBox(type.display),
        style = type.display,
        color = { ink },
    )
}

/** Hanji's search field: the magnifier, what is typed, and a clear button while there is something. */
@Composable
private fun Field(field: TextFieldState, actions: SearchActions) {
    PhoneTextField(
        field,
        stringResource(R.string.search_field_placeholder),
        Modifier.padding(start = Gutter, end = Gutter, top = FieldTop),
        fieldModifier = Modifier.testTag("search:field"),
        leading = VelvetGlyph.Search,
        search = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = KeyboardActionHandler { actions.onSubmit() },
    ) {
        if (field.text.isNotEmpty()) {
            FieldClear(
                stringResource(R.string.search_clear_field),
                {
                    field.setTextAndPlaceCursorAtEnd("")
                    actions.onClear()
                },
                Modifier.testTag("search:clear"),
            )
        }
    }
}

/**
 * The field and the ViewModel say the same text: typing goes up, a recent search chosen elsewhere comes down.
 *
 * The state answers each text the field sent a moment later, so while someone types it is behind: "s" arrives when the
 * field already holds "se". A text the field sent itself is never written back; only one the ViewModel set (a recent
 * search) is. Once the state answers the field's latest text it has caught up, and what was sent is forgotten.
 */
@Composable
private fun SyncField(field: TextFieldState, query: String, actions: SearchActions) {
    val sent = remember { ArrayList<String>() }
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }
            .collect {
                sent += it
                actions.onQueryChange(it)
            }
    }
    LaunchedEffect(query) {
        when {
            query == sent.lastOrNull() -> sent.clear()
            query in sent -> Unit
            field.text.toString() != query -> field.setTextAndPlaceCursorAtEnd(query)
        }
    }
}
