package codes.afk.velvet.feature.settings.appearance.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.AccentPicker
import codes.afk.velvet.core.designsystem.hanji.PaperChoiceCard
import codes.afk.velvet.core.designsystem.motion.pagePart
import codes.afk.velvet.core.designsystem.phone.PageTopBar
import codes.afk.velvet.core.designsystem.phone.TitleUnderTopBar
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.theme.cssLineBox
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.ui.accent
import codes.afk.velvet.core.ui.paper
import codes.afk.velvet.feature.settings.AppearanceActions
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.appearance.choice
import codes.afk.velvet.feature.settings.appearance.detail
import codes.afk.velvet.feature.settings.appearance.note
import codes.afk.velvet.feature.settings.appearance.rememberAccentNames
import codes.afk.velvet.feature.settings.appearance.title

// `.pa`: the eyebrows 26 dp under what is above them and 12 over what they name; the cards 10 apart; the notes 12 and
// 10 under the papers and the accents. The accent picker stands 6 dp wider than the page's gutter each side.
private val EyebrowTop = 26.dp
private val EyebrowBottom = 12.dp
private val CardGap = 10.dp
private val PaperNoteTop = 12.dp
private val AccentNoteTop = 10.dp
private val PickerSide = VelvetSpacing.gutter - 6.dp
private val EndSpace = 40.dp

/**
 * Settings › Appearance on the phone (the mock's `phone-appearance`): Back; the large title; "Paper" with the two
 * papers as live previews (the chosen one ringed in the ink with the accent's radio), a note on the chosen paper;
 * "Accent" with the twelve swatches and a note on what the accent marks. Choosing either calls [actions] and the whole
 * app, this page included, restyles at once.
 */
@Composable
internal fun AppearancePhoneScreen(
    appearance: Appearance,
    actions: AppearanceActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    VelvetTheme(FormFactor.Phone) {
        val colors = VelvetTheme.colors
        val scroll = rememberScrollState()
        Box(modifier.fillMaxSize().drawBehind { drawRect(colors.bg) }.testTag("screen:appearance")) {
            Column(
                Modifier.fillMaxSize()
                    .verticalScroll(scroll)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = TitleUnderTopBar)
            ) {
                AppearanceTitle()
                Papers(appearance.paper, actions, Modifier.pagePart(1))
                Accents(appearance, actions, Modifier.pagePart(2))
                Spacer(Modifier.navigationBarsPadding().height(EndSpace))
            }
            PageTopBar(
                stringResource(R.string.settings_back),
                onBack,
                Modifier.testTag("appearance:top"),
                scrolled = { scroll.value > 0 },
            )
        }
    }
}

@Composable
private fun AppearanceTitle() {
    val display = VelvetTheme.type.display
    val ink = VelvetTheme.colors.fg
    BasicText(
        stringResource(R.string.settings_group_appearance),
        Modifier.padding(horizontal = VelvetSpacing.gutter).pagePart(0, wordsOnly = true).cssLineBox(display),
        style = display,
        color = { ink },
    )
}

/**
 * "Paper": the two papers side by side across the page, where the mock's three stood, as tall as the taller, and what
 * the chosen one is for.
 */
@Composable
private fun Papers(chosen: PaperChoice, actions: AppearanceActions, modifier: Modifier = Modifier) {
    // Velvet's own neutral frame stands for the art on each preview's stage.
    val frame = painterResource(R.drawable.subtitle_preview_frame)
    Column(modifier.padding(horizontal = VelvetSpacing.gutter)) {
        Eyebrow(stringResource(R.string.appearance_paper))
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CardGap)) {
            PaperChoice.entries.forEach { paper ->
                PaperChoiceCard(
                    paper.paper,
                    stringResource(paper.title),
                    stringResource(paper.detail(tv = false)),
                    chosen = paper == chosen,
                    onChoose = { actions.onPaper(paper) },
                    modifier = Modifier.weight(1f).fillMaxHeight().testTag("paper:${paper.name}"),
                    picture = frame,
                )
            }
        }
        Note(stringResource(chosen.note), Modifier.padding(top = PaperNoteTop))
    }
}

/** "Accent": the twelve swatches, two rows of six, and what the accent marks. */
@Composable
private fun Accents(appearance: Appearance, actions: AppearanceActions, modifier: Modifier = Modifier) {
    val names = rememberAccentNames()
    Column(modifier) {
        Eyebrow(stringResource(R.string.appearance_accent), Modifier.padding(horizontal = VelvetSpacing.gutter))
        AccentPicker(
            appearance.accent.accent,
            onChoose = { actions.onAccent(it.choice) },
            label = { names.getValue(it.choice) },
            modifier = Modifier.padding(horizontal = PickerSide),
        )
        Note(
            stringResource(R.string.appearance_accent_note),
            Modifier.padding(start = VelvetSpacing.gutter, end = VelvetSpacing.gutter, top = AccentNoteTop),
        )
    }
}

/** `.ap-eyebrow`: a group's label, uppercased, in the dim ink. */
@Composable
private fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(
        remember(text) { text.uppercase() },
        modifier.padding(top = EyebrowTop, bottom = EyebrowBottom),
        style = VelvetTheme.type.groupLabel,
        color = { ink },
        maxLines = 1,
    )
}

/** `.ap-note`: a sentence under a choice, in the dim ink. */
@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(text, modifier.fillMaxWidth(), style = VelvetTheme.type.sub, color = { ink })
}
