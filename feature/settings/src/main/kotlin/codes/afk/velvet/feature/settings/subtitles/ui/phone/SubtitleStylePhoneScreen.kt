package codes.afk.velvet.feature.settings.subtitles.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.StripUnderTopBar
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.PageGlow
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.followPage
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleActions
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleUiState
import kotlinx.coroutines.delay

/** `.ptl.below`: under the top row, the title 58 dp under the status bar (the mock's 92 under its 34 dp bar). */
private val HeadingTop = 58.dp
internal val Gutter = 16.dp
private val EndSpace = 24.dp
private const val PROBLEM_MILLIS = 4_000L

// The page's parts, in the order they come in (`pagePart`).
private const val PART_PREVIEW = 1
private const val PART_TEXT = 2
private const val PART_READABLE = 3
private const val PART_POSITION = 4
private const val PART_RESET = 5

/**
 * How subtitles look, the mock's `m-substyle.html`: Back over the page; the title; a live preview, a real frame with
 * two lines drawn by the player's own subtitle renderer; then the text (size, colour), what keeps it readable (edge,
 * the box's darkness), where it stands (height, keeping clear of the controls) and the way back to the default style.
 * Each choice is saved as it is made, and the preview follows it.
 */
@Composable
internal fun SubtitleStylePhoneScreen(
    state: SubtitleStyleUiState,
    actions: SubtitleStyleActions,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Phone, VelvetTheme.focusStyle) {
        val scroll = rememberScrollState()
        val page = rememberBackdrop()
        Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:subtitle-style")) {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                PageGlow(Modifier.followPage { scroll.value })
                Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("subtitle-style:list")) {
                    BasicText(
                        stringResource(R.string.subtitle_style_title),
                        Modifier.windowInsetsPadding(WindowInsets.statusBars)
                            .padding(start = Gutter, top = HeadingTop)
                            .pagePart(0, wordsOnly = true)
                            .cssLineBox(VelvetTheme.typography.pageHeading),
                        style = VelvetTheme.typography.pageHeading,
                    )
                    SubtitlePreview(state.frame, state.style, Modifier.pagePart(PART_PREVIEW))
                    TextGroup(state.style, actions, Modifier.pagePart(PART_TEXT))
                    ReadableGroup(state.style, actions, Modifier.pagePart(PART_READABLE))
                    PositionGroup(state.style, actions, Modifier.pagePart(PART_POSITION))
                    ResetGroup(actions, Modifier.pagePart(PART_RESET))
                    Spacer(Modifier.navigationBarsPadding().height(EndSpace))
                }
            }
            StatusBarStrip(page, shown = rememberStripShown { scroll.value }, below = StripUnderTopBar)
            PageTopBar(
                stringResource(R.string.settings_back),
                actions::onBack,
                page,
                Modifier.testTag("subtitle-style:top"),
            )
            Problem(state.couldNotSave, actions, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}

/** A line at the bottom when a choice could not be saved; it goes by itself after a few seconds. */
@Composable
private fun Problem(shown: Boolean, actions: SubtitleStyleActions, modifier: Modifier = Modifier) {
    if (!shown) return
    LaunchedEffect(Unit) {
        delay(PROBLEM_MILLIS)
        actions.onProblemShown()
    }
    BasicText(
        stringResource(R.string.settings_problem_save),
        modifier
            .padding(VelvetSpacing.lg)
            .background(VelvetColors.card, VelvetShapes.group)
            .padding(VelvetSpacing.lg)
            .testTag("subtitle-style:problem"),
        style = VelvetTheme.typography.body.copy(color = VelvetColors.fg),
    )
}
