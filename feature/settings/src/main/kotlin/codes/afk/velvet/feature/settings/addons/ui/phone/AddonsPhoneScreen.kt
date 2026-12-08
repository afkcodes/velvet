package codes.afk.velvet.feature.settings.addons.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.EmptyState
import codes.afk.velvet.core.designsystem.phone.GroupHead
import codes.afk.velvet.core.designsystem.phone.GroupPlace
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.settings.AddonRow
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.addons.AddonsActions
import codes.afk.velvet.feature.settings.addons.AddonsUiState
import codes.afk.velvet.feature.settings.ui.Choice
import codes.afk.velvet.feature.settings.ui.ChoiceDialog
import codes.afk.velvet.feature.settings.ui.ProblemNote
import codes.afk.velvet.feature.settings.ui.SettingsTexts
import codes.afk.velvet.feature.settings.ui.contentType
import codes.afk.velvet.feature.settings.ui.menu
import codes.afk.velvet.feature.settings.ui.phone.PhoneRow
import codes.afk.velvet.feature.settings.ui.phone.rememberShowChoice
import codes.afk.velvet.feature.settings.ui.rememberSettingsTexts
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay

// Settings' own measures (`.pa`): the card as far under the title as cards stand apart; the note 12 dp under it, as
// the Appearance page's notes stand under what they speak of; 40 dp of room at the foot.
private val NoteTop = 12.dp
private val EndSpace = 40.dp
private const val PROBLEM_MILLIS = 4_000L

/**
 * Settings › Add-ons on the phone, pushed over Settings from its Add-ons row: Back; the large title; every add-on as
 * Settings listed it (its name, what it offers, its status pill), then "Add an add-on", and a note on their order. A
 * tap on an add-on opens its page; holding it raises its Move up, Move down and Remove as the app's one sheet (a dialog
 * where there is no sheet). With none it is Hanji's empty state, its one way on Add an add-on. Until the stored list is
 * read it shows only its title, so it never says "none" of add-ons it has.
 */
@Composable
internal fun AddonsPhoneScreen(
    state: AddonsUiState,
    actions: AddonsActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Phone) {
        val colors = VelvetTheme.colors
        val texts = rememberSettingsTexts()
        val list = rememberLazyListState()
        val addons = state.addons
        var menu by remember { mutableStateOf<Choice.Addon?>(null) }
        // The page's rows hold only an add-on's menu.
        val showMenu = rememberShowChoice { (it as Choice.Addon).menu(addons.orEmpty(), actions, texts) {} }
        val raise =
            remember(showMenu) {
                { next: Choice ->
                    if (showMenu != null) showMenu(next) else menu = next as Choice.Addon
                }
            }
        Box(modifier.fillMaxSize().drawBehind { drawRect(colors.bg) }.testTag("screen:addons")) {
            if (addons?.isEmpty() == true) {
                NoAddons(actions)
            } else {
                AddonsList(addons, actions, texts, list, raise)
            }
            PageTopBar(
                stringResource(R.string.settings_back),
                onBack,
                Modifier.testTag("addons:top"),
                scrolled = { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0 },
            )
            Problem(state.couldNotChange, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            menu?.let { shown ->
                val close = { menu = null }
                ChoiceDialog(shown.menu(addons.orEmpty(), actions, texts, close), tv = false, close)
            }
        }
    }
}

/** The title, the add-ons and Add an add-on as one card, and the note, in one lazy list. */
@Composable
private fun AddonsList(
    addons: ImmutableList<AddonRow>?,
    actions: AddonsActions,
    texts: SettingsTexts,
    list: LazyListState,
    onMenu: (Choice) -> Unit,
) {
    val rows = remember(addons, actions, texts) { addons?.let { addonsPageRows(it, actions, texts) }.orEmpty() }
    LazyColumn(Modifier.fillMaxSize().testTag("addons:list"), state = list) {
        item(key = "title", contentType = "title") { AddonsTitle() }
        if (rows.isEmpty()) return@LazyColumn
        item(key = "head", contentType = "head") {
            GroupHead(null, Modifier.padding(horizontal = VelvetSpacing.gutter).pagePart(1))
        }
        itemsIndexed(rows, key = { _, row -> row.key }, contentType = { _, row -> row.contentType }) { index, row ->
            val place = GroupPlace.of(index, rows.size)
            PhoneRow(row, place, onMenu, Modifier.padding(horizontal = VelvetSpacing.gutter).pagePart(1))
        }
        item(key = "note", contentType = "note") { Note(Modifier.pagePart(2)) }
    }
}

/** No add-on yet: the title, and under it Hanji's empty state, its one way on Add an add-on. */
@Composable
private fun NoAddons(actions: AddonsActions) {
    Column(Modifier.fillMaxSize()) {
        AddonsTitle()
        EmptyState(
            VelvetGlyph.Addons,
            stringResource(R.string.addons_empty_title),
            stringResource(R.string.addons_empty_body),
            Modifier.weight(1f).testTag("addons:empty"),
        ) {
            Box(Modifier.heightIn(min = MinimumTouchTarget), contentAlignment = Alignment.Center) {
                PillButton(
                    stringResource(R.string.settings_add_addon),
                    actions::onAddAddon,
                    Modifier.testTag("addons:add"),
                    kind = ButtonKind.Primary,
                    icon = VelvetGlyph.Plus,
                )
            }
        }
    }
}

@Composable
private fun AddonsTitle() {
    val display = VelvetTheme.type.display
    val ink = VelvetTheme.colors.fg
    BasicText(
        stringResource(R.string.settings_group_addons),
        Modifier.windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = TitleUnderTopBar)
            .pagePart(0, wordsOnly = true)
            .cssLineBox(display),
        style = display,
        color = { ink },
    )
}

/** `.ap-note`: the order they are asked in, and what holding one does, in the dim ink. */
@Composable
private fun Note(modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(
        stringResource(R.string.addons_note),
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = NoteTop, bottom = EndSpace),
        style = VelvetTheme.type.sub,
        color = { ink },
    )
}

/** A line at the bottom when an add-on could not be moved or removed; it goes by itself after a few seconds. */
@Composable
private fun Problem(couldNotChange: Boolean, actions: AddonsActions, modifier: Modifier = Modifier) {
    if (!couldNotChange) return
    LaunchedEffect(Unit) {
        delay(PROBLEM_MILLIS)
        actions.onProblemShown()
    }
    ProblemNote(
        stringResource(R.string.settings_problem_addons),
        modifier.padding(VelvetSpacing.s4).testTag("addons:problem"),
    )
}
