package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rememberPressed
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.speedLabel
import java.util.Locale

// `.opts`: a capsule of frost 48 tall, padding 4, its buttons 2 apart; each 40 tall, 12 in and 15 after its words.
private val BarHeight = 48.dp
private val BarInset = 4.dp
private val ButtonGap = 2.dp
private val ButtonHeight = 40.dp

// A button answers the bar's whole 48 dp height (the 4 dp inset above and below it is its own), and the glyph-only
// "More", 44 wide, the 4 dp of the bar's end inset: where it stands and what it draws are as they were.
private val ButtonBleed = (BarHeight - ButtonHeight) / 2
private val MoreBleed = 4.dp
private val ButtonStart = 12.dp
private val ButtonEnd = 15.dp
private val ContentGap = 7.dp
private val Glyph = 20.dp

/** `.opts button.on`: the chrome's ink at 12 % behind the button whose panel or popover is open. */
private val Lit = VelvetColors.chrome.copy(alpha = .12f)

/**
 * Where each button of the options bar stands, so a popover can rise over the button that opened it: centres in the
 * window's coordinates, written as the bar is placed and read while the popover is placed (nothing recomposes).
 */
@Stable
internal class OptionAnchors {
    private val centers = mutableStateMapOf<OptionKey, Float>()

    fun centerOf(key: OptionKey): Float? = centers[key]

    fun place(key: OptionKey, centerX: Float) {
        if (centers[key] != centerX) centers[key] = centerX
    }
}

private fun Modifier.anchor(anchors: OptionAnchors, key: OptionKey, trailing: Float = 0f): Modifier = onPlaced {
    anchors.place(key, it.positionInRoot().x + (it.size.width - trailing) / 2f)
}

/**
 * The options bar (`.opts`): what a viewer changes while watching, each with what it is set to. Episodes and Next only
 * for an episode that has them; the button of the open panel or popover is lit, its glyph filled.
 */
@Composable
internal fun OptionsBar(
    state: PlayerUiState,
    actions: PlayerActions,
    backdrop: Backdrop?,
    anchors: OptionAnchors,
    modifier: Modifier = Modifier,
) {
    val open = remember(actions) { { panel: PlayerPanel -> actions.controls.onOpenPanel(panel) } }
    val buttons = remember(state.panel, anchors, open) { PanelButtons(state.panel.option, anchors, open) }
    val speed = remember(state.tuning.speed) { speedLabel(state.tuning.speed) }
    Row(
        modifier.frostGlass(backdrop).height(BarHeight).padding(start = BarInset).testTag("player:options"),
        horizontalArrangement = Arrangement.spacedBy(ButtonGap),
    ) {
        if (state.episode != null) {
            PanelOption(buttons, PlayerPanel.Episodes, RemixIcon.Episodes, stringResource(R.string.player_episodes))
        }
        PanelOption(
            buttons,
            PlayerPanel.Subtitles,
            RemixIcon.Captions,
            stringResource(R.string.player_subtitles),
            state.subtitleWord,
        )
        PanelOption(buttons, PlayerPanel.Audio, RemixIcon.Audio, stringResource(R.string.player_audio), state.audioWord)
        PanelOption(buttons, PlayerPanel.Speed, RemixIcon.Speed, stringResource(R.string.player_speed), speed)
        PanelOption(buttons, PlayerPanel.Fit, RemixIcon.PictureFit, stringResource(R.string.player_fit))
        state.nextEpisode?.let { next ->
            Option(
                RemixIcon.NextEpisode,
                stringResource(R.string.player_next),
                null,
                lit = false,
                { actions.moments.onPlayEpisode(next) },
                Modifier.testTag("player:next"),
            )
        }
        PanelOption(buttons, PlayerPanel.Menu, RemixIcon.More, label = null)
    }
}

/** What the bar's buttons that open a panel share: which one is lit, where they stand, and how a panel opens. */
private class PanelButtons(val lit: OptionKey?, val anchors: OptionAnchors, val open: (PlayerPanel) -> Unit)

/** A button that opens [panel]: lit while it is open, anchored for its popover to rise over it. */
@Composable
private fun PanelOption(
    buttons: PanelButtons,
    panel: PlayerPanel,
    icon: RemixIcon,
    label: String?,
    value: String? = null,
) {
    val key = checkNotNull(panel.option) { "$panel has no button" }
    val trailing = if (label == null) MoreBleed else 0.dp
    Option(
        icon,
        label,
        value,
        buttons.lit == key,
        { buttons.open(panel) },
        Modifier.anchor(buttons.anchors, key, with(LocalDensity.current) { trailing.toPx() })
            .testTag("player:open-${panel.name.lowercase(Locale.ROOT)}"),
    )
}

/**
 * One button of the bar: its [icon] (the line at rest, the fill while [lit] or under the finger), its [label] and what
 * it is set to ([value]). Without a label it is the glyph alone ("More"), as wide as it is tall plus 4.
 */
@Composable
private fun Option(
    icon: RemixIcon,
    label: String?,
    value: String?,
    lit: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    val typography = VelvetTheme.typography.player
    val description = label ?: stringResource(R.string.player_more)
    Row(
        modifier
            .pressable(onClick, source = source, contentDescription = description)
            .padding(top = ButtonBleed, bottom = ButtonBleed, end = if (label == null) MoreBleed else 0.dp)
            .height(ButtonHeight)
            .background(if (lit) Lit else Color.Transparent, VelvetShapes.pill)
            .padding(start = ButtonStart, end = if (label == null) ButtonStart else ButtonEnd),
        horizontalArrangement = Arrangement.spacedBy(ContentGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(icon, null, Modifier.size(Glyph), active = lit || pressed.value, tint = VelvetColors.chrome)
        label?.let { BasicText(it, style = typography.option, maxLines = 1) }
        value?.let { BasicText(it, style = typography.optionValue, maxLines = 1) }
    }
}
