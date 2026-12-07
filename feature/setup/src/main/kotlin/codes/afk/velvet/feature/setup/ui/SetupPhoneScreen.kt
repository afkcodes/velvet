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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetMark
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.ActionPill
import codes.afk.velvet.core.designsystem.phone.GlassCapsuleButton
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.setup.R
import codes.afk.velvet.feature.setup.SetupUiState

// `.setup`: 266 dp under the status bar (the mock's 300 under its 34 dp bar), 20 dp in; the 40 dp mark, the title 16
// dp under it, the words 10 under that, the field 22 under them.
private val ContentTop = 266.dp
private val ContentSide = 20.dp
private val MarkSize = 40.dp
private val TitleTop = 16.dp
private val IntroTop = 10.dp
internal val FieldTop = 22.dp

// `.cta`: 16 dp in, 34 dp over the bottom of the screen (10 over the gesture area's 24).
private val ActionSide = 16.dp
private val ActionFoot = 10.dp

// Settings is where Home's is (`TopRow`): laid out 48 dp, 3 dp under the status bar, its capsule 16 dp from the edge.
private val SettingsTop = 3.dp
private val SettingsEnd = 14.dp

// `.restorepill`: 14 dp over the Add pill, from its 44 dp capsule; it is laid out 48 dp tall, so 2 dp less here.
private val RestoreGap = 12.dp

/** Air under the last row, so it does not end against the call to action when scrolled to the end. */
private val ContentFoot = 16.dp

/**
 * First run on the phone, the mock's `setup.html`: a wall of the posters Velvet already holds fading into the page
 * (none on the very first run), the Velvet mark, one sentence, one field of frost with Paste, the add-ons added so far,
 * a note that the link stays here, Settings at the top right and (while nothing is added) "Restore from a backup" over
 * the one way on at the foot: Add while a link is typed, Continue once an add-on is in. The keyboard's Go key adds too.
 * The call to action rides over the keyboard and the page scrolls in the room above it.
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
    val stage = rememberBackdrop()
    Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:setup")) {
        Box(Modifier.fillMaxSize().backdropSource(stage)) {
            PageGlow()
            PosterWall(state.wall)
        }
        // The page lives in the room above the call to action, which rides over the keyboard: it scrolls when it does
        // not fit, and nothing is ever under the pill.
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Header(Modifier.pagePart(0))
                LinkForm(state, link, submit, onToggleAiostreams, stage, Modifier.pagePart(1))
                Spacer(Modifier.height(ContentFoot))
            }
            CallToAction(state, link, submit, onContinue, onRestore, stage)
        }
        if (onOpenSettings != null) {
            GlassCapsuleButton(
                VelvetGlyph.Settings,
                stringResource(R.string.setup_settings),
                onOpenSettings,
                stage,
                Modifier.align(Alignment.TopEnd)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = SettingsTop, end = SettingsEnd)
                    .testTag("setup:settings"),
            )
        }
    }
}

@Composable
private fun Header(modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography
    Column(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = ContentSide, end = ContentSide, top = ContentTop),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VelvetMark(stringResource(R.string.setup_brand), size = MarkSize)
        BasicText(
            stringResource(R.string.setup_title),
            Modifier.padding(top = TitleTop).cssLineBox(typography.pageHeading),
            style = typography.pageHeading.copy(textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.setup_intro_phone),
            Modifier.padding(top = IntroTop),
            style = typography.lead.copy(textAlign = TextAlign.Center),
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
    stage: Backdrop,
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
        // Restoring is for a phone with nothing on it: once an add-on is in, the pill has done its job.
        if (onRestore != null && state.added.isEmpty()) {
            RestorePill(onRestore, stage, Modifier.padding(bottom = RestoreGap).testTag("setup:restore"))
        }
        ActionPill(
            stringResource(label),
            if (continues) onContinue else submit,
            Modifier.fillMaxWidth().testTag(if (continues) "setup:continue" else "setup:add"),
        )
    }
}
