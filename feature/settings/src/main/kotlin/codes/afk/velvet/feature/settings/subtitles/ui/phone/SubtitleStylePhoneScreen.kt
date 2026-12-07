package codes.afk.velvet.feature.settings.subtitles.ui.phone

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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleActions
import codes.afk.velvet.feature.settings.subtitles.SubtitleStyleUiState
import codes.afk.velvet.feature.settings.ui.ProblemNote
import kotlinx.coroutines.delay

private val EndSpace = 24.dp
private const val PROBLEM_MILLIS = 4_000L

// The page's parts, in the order they come in (`pagePart`).
private const val PART_PREVIEW = 1
private const val PART_TEXT = 2
private const val PART_READABLE = 3
private const val PART_POSITION = 4
private const val PART_RESET = 5

/**
 * How subtitles look: Back over the page; the large title; a live preview, a real frame with two lines drawn by the
 * player's own subtitle renderer; then the text (size, colour), what keeps it readable (edge, the box's darkness),
 * where it stands (height, keeping clear of the controls) and the way back to the default style, as Hanji's settings
 * rows with segmented choices under their labels. Each choice is saved as it is made, and the preview follows it.
 */
@Composable
internal fun SubtitleStylePhoneScreen(
    state: SubtitleStyleUiState,
    actions: SubtitleStyleActions,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Phone) {
        val colors = VelvetTheme.colors
        val display = VelvetTheme.type.display
        val scroll = rememberScrollState()
        Box(modifier.fillMaxSize().drawBehind { drawRect(colors.bg) }.testTag("screen:subtitle-style")) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll).testTag("subtitle-style:list")) {
                BasicText(
                    stringResource(R.string.subtitle_style_title),
                    Modifier.windowInsetsPadding(WindowInsets.statusBars)
                        .padding(start = VelvetSpacing.gutter, top = TitleUnderTopBar)
                        .pagePart(0, wordsOnly = true)
                        .cssLineBox(display),
                    style = display,
                    color = { colors.fg },
                )
                SubtitlePreview(state.frame, state.style, Modifier.pagePart(PART_PREVIEW))
                TextGroup(state.style, actions, Modifier.pagePart(PART_TEXT))
                ReadableGroup(state.style, actions, Modifier.pagePart(PART_READABLE))
                PositionGroup(state.style, actions, Modifier.pagePart(PART_POSITION))
                ResetGroup(actions, Modifier.pagePart(PART_RESET))
                Spacer(Modifier.navigationBarsPadding().height(EndSpace))
            }
            PageTopBar(
                stringResource(R.string.settings_back),
                actions::onBack,
                Modifier.testTag("subtitle-style:top"),
                scrolled = { scroll.value > 0 },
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
    ProblemNote(
        stringResource(R.string.settings_problem_save),
        modifier.padding(VelvetSpacing.s4).testTag("subtitle-style:problem"),
    )
}
