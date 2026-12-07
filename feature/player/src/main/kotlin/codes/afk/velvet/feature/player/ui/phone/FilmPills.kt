package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rememberPressed
import codes.afk.velvet.core.designsystem.phone.touchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlaceholderNoteUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SkipKind
import codes.afk.velvet.feature.player.SkipUi
import codes.afk.velvet.feature.player.StepDownUi
import codes.afk.velvet.feature.player.ui.words

// `.skip`: 44 tall, 14 in and 18 after, its glyph 20, 8 apart.
private val PillHeight = 44.dp
private val PillStart = 14.dp
private val PillEnd = 18.dp
private val PillGap = 8.dp
private val PillGlyph = 20.dp

/**
 * "Skip intro" or "Skip recap" (`.skip`): one pill of glass, its glyph the line at rest and the fill under the finger.
 */
@Composable
internal fun SkipPill(skip: SkipUi, actions: PlayerActions, picture: Backdrop?, modifier: Modifier = Modifier) {
    FilmPill(
        VelvetGlyph.NextEpisode,
        stringResource(if (skip.kind == SkipKind.Recap) R.string.player_skip_recap else R.string.player_skip_intro),
        actions.moments::onSkip,
        picture,
        "player:skip",
        modifier,
    )
}

/**
 * The step down, in Skip's pill: the notice "Switched to 1080p to keep playing", which only says; or the offer "Switch
 * to 1080p to keep playing", which switches. The glyph is the releases' (another release of the same film).
 */
@Composable
internal fun StepDownPill(
    stepDown: StepDownUi,
    actions: PlayerActions,
    picture: Backdrop?,
    modifier: Modifier = Modifier,
) {
    FilmPill(
        VelvetGlyph.Layers,
        stepDown.words(),
        if (stepDown.offered) actions.moments::onStepDown else null,
        picture,
        if (stepDown.offered) "player:step-down" else "player:stepped-down",
        modifier,
    )
}

/** "That source wasn't the real film. Playing the next one.", in the step down's pill: it only says. */
@Composable
internal fun PlaceholderPill(note: PlaceholderNoteUi, picture: Backdrop?, modifier: Modifier = Modifier) {
    FilmPill(VelvetGlyph.Layers, note.words(), null, picture, "player:placeholder-note", modifier)
}

/**
 * The pill of glass over the film (`.skip`): a glyph and its words; with [onClick] it is pressed, else it only says.
 */
@Composable
private fun FilmPill(
    icon: VelvetGlyph,
    words: String,
    onClick: (() -> Unit)?,
    picture: Backdrop?,
    tag: String,
    modifier: Modifier = Modifier,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    val press =
        if (onClick == null) Modifier
        // It stands on its foot line, so its 48 dp target grows upward and nothing moves.
        else Modifier.pressable(onClick, source = source).touchTarget(Alignment.BottomCenter)
    Row(
        modifier
            .then(press)
            .frostGlass(picture)
            .height(PillHeight)
            .padding(start = PillStart, end = PillEnd)
            .testTag(tag),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(icon, null, Modifier.size(PillGlyph), active = pressed.value, tint = VelvetColors.chrome)
        BasicText(words, style = VelvetTheme.typography.player.skip)
    }
}
