package codes.afk.velvet.feature.search.ui.phone

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.Room
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.followPage
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.ui.CardMenuSheet
import codes.afk.velvet.core.ui.rememberRoomPictures
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.search.R
import codes.afk.velvet.feature.search.SearchActions
import codes.afk.velvet.feature.search.SearchContent
import codes.afk.velvet.feature.search.SearchUiState
import kotlinx.collections.immutable.persistentListOf

// `.ptl`: the page's title 18 dp under the status bar (the mock's 52 under its 34 dp bar), 16 dp in.
internal val Gutter = 16.dp
private val HeadingTop = 18.dp

// `.field`: 14 dp under the title, a capsule of frost 48 tall; 16 dp before a 20 dp glyph, 10 between its parts, 8 dp
// after the 36 dp clear button.
private val FieldTop = 14.dp
private val FieldHeight = 48.dp
private val FieldStart = 16.dp
private val FieldEnd = 8.dp
private val FieldGap = 10.dp
private val FieldGlyph = 20.dp
private val ClearSize = 36.dp

/** `.room.soft`: the top result's light is dimmer than Home's (brightness .6 where Home's is .72). */
private const val SOFT_ROOM_DIM = .17f

/**
 * Search on the phone, the mock's `search.html` and `search-dune.html`: the page's title and its field of frost, then
 * what the field has found. With nothing typed it offers the recent searches as chips; while the add-ons are asked it
 * holds still blocks where the answer will land; found, it shows the top result (its poster, rating, year and length,
 * Play and My List) under the top result's own light, and the movies and the series as rows; with nothing found it says
 * whom it asked and offers what was probably meant. The page scrolls under the app's floating tab bar and the status
 * bar's strip. A long press on a poster raises its menu as the sheet ([CardMenuSheet]).
 */
@Composable
internal fun SearchPhoneScreen(state: SearchUiState, actions: SearchActions, modifier: Modifier = Modifier) {
    val arrived = rememberArrivedAfter(state.content == SearchContent.Searching)
    CardMenuSheet(state.menu, actions::onMenuAction, actions::onDismissMenu)
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val scroll = rememberScrollState()
        // The page, which the status bar's strip blurs; and its stage (the glow, or the top result's light), which
        // the field, the chips and the buttons on the page frost.
        val page = rememberBackdrop()
        val stage = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:search")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                SearchStage(state, Modifier.followPage { scroll.value }.backdropSource(stage))
                SearchPage(state, actions, stage, scroll, arrived)
            }
            StatusBarStrip(page, shown = rememberStripShown { scroll.value })
        }
    }
}

@Composable
private fun SearchPage(
    state: SearchUiState,
    actions: SearchActions,
    stage: Backdrop,
    scroll: ScrollState,
    arrived: Boolean,
) {
    Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("search:list")) {
        BasicText(
            stringResource(R.string.search_title),
            Modifier.windowInsetsPadding(WindowInsets.statusBars)
                .padding(start = Gutter, top = HeadingTop)
                .cssLineBox(VelvetTheme.typography.pageHeading),
            style = VelvetTheme.typography.pageHeading,
        )
        Field(state.query, actions, stage)
        Column(Modifier.arrival(arrived)) {
            when (val content = state.content) {
                SearchContent.Idle -> NothingTyped(state.recent, state.browse, actions, stage)
                SearchContent.Searching -> Searching()
                is SearchContent.Empty -> NothingFound(state.query, content, actions, stage)
                is SearchContent.Found -> Found(content, actions, stage)
            }
        }
        Spacer(Modifier.height(tabBarClearance()))
    }
}

/**
 * What the page stands on, moving with it: the top result's light when there is one (Home's room of its poster, a
 * little dimmer), else the warm glow at the top of every browsing page.
 */
@Composable
private fun SearchStage(state: SearchUiState, modifier: Modifier = Modifier) {
    val poster = (state.content as? SearchContent.Found)?.top?.title?.poster
    if (poster == null) {
        PageGlow(modifier)
        return
    }
    val urls = remember(poster) { persistentListOf(poster) }
    val picture = rememberRoomPictures(urls).value[poster]
    Room(
        picture,
        modifier.drawWithContent {
            drawContent()
            drawRect(VelvetColors.page.copy(alpha = SOFT_ROOM_DIM))
        },
    )
}

/** The field of frost: the search glyph, what is typed, and a button that empties it while there is something. */
@Composable
private fun Field(query: String, actions: SearchActions, stage: Backdrop) {
    val field = rememberTextFieldState(query)
    SyncField(field, query, actions)
    val typography = VelvetTheme.typography
    Row(
        Modifier.padding(start = Gutter, end = Gutter, top = FieldTop)
            .fillMaxWidth()
            .height(FieldHeight)
            .frostGlass(stage)
            .padding(start = FieldStart, end = FieldEnd),
        horizontalArrangement = Arrangement.spacedBy(FieldGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Search, null, Modifier.size(FieldGlyph), tint = VelvetColors.fg3)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (field.text.isEmpty()) {
                BasicText(
                    stringResource(R.string.search_field_placeholder),
                    style = typography.field.copy(color = VelvetColors.fg3),
                )
            }
            BasicTextField(
                state = field,
                modifier = Modifier.fillMaxWidth().testTag("search:field"),
                textStyle = typography.field,
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(VelvetColors.fg),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = KeyboardActionHandler { actions.onSubmit() },
            )
        }
        if (field.text.isNotEmpty()) ClearButton(field, actions)
    }
}

@Composable
private fun ClearButton(field: TextFieldState, actions: SearchActions) {
    Box(
        Modifier.pressable(
                {
                    field.setTextAndPlaceCursorAtEnd("")
                    actions.onClear()
                },
                contentDescription = stringResource(R.string.search_clear_field),
            )
            .size(ClearSize)
            .testTag("search:clear"),
        contentAlignment = Alignment.Center,
    ) {
        // `ico('clear')`: the filled glyph, always.
        VelvetIcon(VelvetGlyph.ClearField, null, Modifier.size(FieldGlyph), active = true, tint = VelvetColors.fg2)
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
