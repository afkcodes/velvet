package codes.afk.velvet.feature.settings.appearance.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.TvAccentPicker
import codes.afk.velvet.core.designsystem.hanji.TvPaperChoiceCard
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.ui.accent
import codes.afk.velvet.core.ui.paper
import codes.afk.velvet.feature.settings.AppearanceActions
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.appearance.choice
import codes.afk.velvet.feature.settings.appearance.detail
import codes.afk.velvet.feature.settings.appearance.rememberAccentNames
import codes.afk.velvet.feature.settings.appearance.title
import codes.afk.velvet.feature.settings.ui.outset

// `.ta-main`: the eyebrows 10 dp over what they name, "Accent" 18 dp under the papers; the papers 16 apart; the accent
// picker 4 dp wider than the pane each side.
private val EyebrowBottom = 10.dp
private val AccentTop = 18.dp
private val CardGap = 16.dp
private val PickerOutset = 4.dp

/**
 * Settings › Appearance on TV (the mock's `tv-appearance`), the pane right of the sections: "Paper" with the two papers
 * as live previews across the pane, where the mock's three stood (the chosen one ringed in the ink with the accent's
 * radio), then "Accent" with the twelve swatches as a D-pad grid. [entry] is the chosen paper's: focus comes into the
 * pane there. OK on either calls [actions], and the whole app, this pane included, restyles at once; focus stays where
 * it was.
 */
@Composable
internal fun AppearanceTvPane(
    appearance: Appearance,
    actions: AppearanceActions,
    entry: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val names = rememberAccentNames()
    // Velvet's own neutral frame stands for the art on each preview's stage.
    val frame = painterResource(R.drawable.subtitle_preview_frame)
    Column(modifier.testTag("settings:appearance")) {
        Eyebrow(stringResource(R.string.appearance_paper))
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CardGap)) {
            PaperChoice.entries.forEach { paper ->
                val chosen = paper == appearance.paper
                TvPaperChoiceCard(
                    paper.paper,
                    stringResource(paper.title),
                    stringResource(paper.detail(tv = true)),
                    chosen = chosen,
                    onChoose = { actions.onPaper(paper) },
                    modifier =
                        Modifier.weight(1f)
                            .fillMaxHeight()
                            .then(if (chosen) Modifier.focusRequester(entry) else Modifier)
                            .testTag("paper:${paper.name}"),
                    picture = frame,
                )
            }
        }
        Eyebrow(stringResource(R.string.appearance_accent), Modifier.padding(top = AccentTop))
        TvAccentPicker(
            appearance.accent.accent,
            onChoose = { actions.onAccent(it.choice) },
            label = { names.getValue(it.choice) },
            modifier = Modifier.outset(PickerOutset),
        )
    }
}

/** `.ap-eyebrow`: a group's label, uppercased, in the dim ink. */
@Composable
private fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(
        remember(text) { text.uppercase() },
        modifier.padding(bottom = EyebrowBottom),
        style = VelvetTheme.type.groupLabel,
        color = { ink },
        maxLines = 1,
    )
}
