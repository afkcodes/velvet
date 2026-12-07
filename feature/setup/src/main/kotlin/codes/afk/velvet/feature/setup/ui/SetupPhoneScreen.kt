package codes.afk.velvet.feature.setup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetMark
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupUiState

// `.setup`: 266 dp under the status bar (the mock's 300 under its 34 dp bar), a gutter in; the 40 dp mark, the title 16
// dp under it, the words 10 under that, the field 22 under them.
private val ContentTop = 266.dp
private val ContentSide = VelvetSpacing.gutter
private val MarkSize = 40.dp
private val TitleTop = 16.dp
private val IntroTop = 10.dp
internal val FieldTop = 22.dp

// The one way on: a gutter in, 10 dp over the gesture area.
private val ActionSide = VelvetSpacing.gutter
private val ActionFoot = 10.dp

// Settings is where a page's Back is (`.pa-bar`), at the other side: a 40 dp circle 8 dp under the status bar and a
// gutter in. It answers in 48 dp, so its padding is that less the 4 dp it adds each side.
private val SettingsCircle = 40.dp
private val SettingsGlyph = 22.dp
private val SettingsBleed = (MinimumTouchTarget - SettingsCircle) / 2
private val SettingsTop = 8.dp - SettingsBleed
private val SettingsEnd = VelvetSpacing.gutter - SettingsBleed

/** Restore stands 12 dp over the one way on. */
private val RestoreGap = VelvetSpacing.s3

/** Air under the last row, so it does not end against the call to action when scrolled to the end. */
private val ContentFoot = VelvetSpacing.s4

/**
 * First run on the phone, on the paper: a wall of the posters Velvet already holds fading into the page (none on the
 * very first run), the Velvet mark, one sentence, Hanji's field with Paste, the add-ons added so far (each "Added" in
 * the ready green), a note that the link stays here, Settings at the top right and (while nothing is added) "Restore
 * from a backup" over the one way on at the foot: Add while a link is typed, Continue once an add-on is in. The
 * keyboard's Go key adds too. The call to action rides over the keyboard and the page scrolls in the room above it.
 */
@Composable
internal fun SetupPhoneScreen(
    state: SetupUiState,
    onAdd: (String) -> Unit,
    onToggleAiostreams: () -> Unit,
    onLinkChange: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSettings: (() -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
) {
    val link = rememberLinkField(state.added.size, onLinkChange)
    val focus = LocalFocusManager.current
    val submit = {
        focus.clearFocus()
        if (!state.isAdding) onAdd(link.text.toString())
    }
    Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:setup")) {
        PosterWall(state.wall)
        // The page lives in the room above the call to action, which rides over the keyboard: it scrolls when it does
        // not fit, and nothing is ever under the pill.
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Header(Modifier.pagePart(0))
                LinkForm(state, link, submit, onToggleAiostreams, Modifier.pagePart(1))
                Spacer(Modifier.height(ContentFoot))
            }
            CallToAction(state, link, submit, onContinue, onRestore)
        }
        if (onOpenSettings != null) {
            // Over the wall it carries its own dark; on the bare page it is the page's secondary circle.
            CircleButton(
                VelvetGlyph.Settings,
                stringResource(R.string.setup_settings),
                onOpenSettings,
                Modifier.align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = SettingsTop, end = SettingsEnd)
                    .testTag("setup:settings"),
                kind = if (state.wall.isEmpty()) ButtonKind.Secondary else ButtonKind.Over,
                diameter = SettingsCircle,
                glyph = SettingsGlyph,
            )
        }
    }
}

@Composable
private fun Header(modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val title = remember(type) { type.display.copy(textAlign = TextAlign.Center) }
    val intro = remember(type) { type.story.copy(textAlign = TextAlign.Center) }
    Column(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = ContentSide, end = ContentSide, top = ContentTop),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VelvetMark(stringResource(R.string.setup_brand), size = MarkSize, tint = colors.fg)
        BasicText(
            stringResource(R.string.setup_title),
            Modifier.padding(top = TitleTop).cssLineBox(title),
            style = title,
            color = { colors.fg },
        )
        BasicText(
            stringResource(R.string.setup_intro_phone),
            Modifier.padding(top = IntroTop),
            style = intro,
            color = { colors.fgDim },
        )
    }
}

/** The one way on: Add while a link is typed (or nothing is in yet), Continue once an add-on is in. */
@Composable
private fun CallToAction(
    state: SetupUiState,
    link: TextFieldState,
    submit: () -> Unit,
    onContinue: () -> Unit,
    onRestore: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val continues = state.canContinue && link.text.isEmpty()
    val label =
        when {
            continues -> R.string.setup_continue
            state.isAdding -> R.string.setup_adding
            else -> R.string.setup_add_phone
        }
    Column(
        modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(start = ActionSide, end = ActionSide, bottom = ActionFoot),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Restoring is for a phone with nothing on it: once an add-on is in, the pill has done its job. It is Hanji's
        // large secondary pill, so the whole of what is drawn answers the thumb.
        if (onRestore != null && state.added.isEmpty()) {
            PillButton(
                stringResource(R.string.setup_restore),
                onRestore,
                Modifier.padding(bottom = RestoreGap).testTag("setup:restore"),
                size = ButtonSize.Large,
                icon = VelvetGlyph.Refresh,
            )
        }
        PillButton(
            stringResource(label),
            if (continues) onContinue else submit,
            Modifier.fillMaxWidth().testTag(if (continues) "setup:continue" else "setup:add"),
            kind = ButtonKind.Primary,
            size = ButtonSize.Large,
        )
    }
}
