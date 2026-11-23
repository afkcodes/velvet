package codes.afk.velvet.feature.player.ui.phone

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.PhoneCircleIconButton
import codes.afk.velvet.core.designsystem.phone.Pressable
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SEEK_STEP_MS
import codes.afk.velvet.feature.player.ui.BufferingIndicator
import codes.afk.velvet.feature.player.ui.PreparingNote
import codes.afk.velvet.feature.player.ui.Scrubber

private val ScrimHeight = 132.dp
private val PlayButtonSize = 72.dp
private val PlayGlyph = 30.dp
private val TransportGap = 40.dp
private val EdgeInset = VelvetSpacing.lg

/** The height the controls take at the bottom, which subtitles and the resume pill stay above. */
internal val BottomControlsHeight = 72.dp

/**
 * Everything drawn over the picture while the controls are shown: the title and the buttons that open panels along the
 * top, play and pause with the two 10-second jumps in the middle, and the scrub bar along the bottom. Soft scrims
 * behind the top and bottom keep them readable over any frame.
 */
@Composable
internal fun PhoneControls(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    val failed = state.playback is PlaybackUi.Failed
    Box(modifier.fillMaxSize().testTag("player:controls")) {
        Scrim(top = true)
        if (!failed) Scrim(top = false)
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = EdgeInset, vertical = VelvetSpacing.md)
        ) {
            TopBar(state, actions)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (!failed && state.panel == PlayerPanel.None) Centre(state, actions)
            }
            if (!failed) {
                Scrubber(
                    live,
                    onScrubStart = actions.transport::onScrubStart,
                    onScrubEnd = actions.transport::onScrubEnd,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun BoxScope.Scrim(top: Boolean) {
    val colors = listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)
    Box(
        Modifier.fillMaxWidth()
            .height(ScrimHeight)
            .align(if (top) Alignment.TopCenter else Alignment.BottomCenter)
            .background(Brush.verticalGradient(if (top) colors else colors.reversed()))
    )
}

@Composable
private fun TopBar(state: PlayerUiState, actions: PlayerActions) {
    val typography = VelvetTheme.typography
    Row(
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PhoneCircleIconButton(
            RemixIcon.ChevronLeft,
            stringResource(R.string.player_back),
            actions.leave::onBack,
            Modifier.testTag("player:back"),
        )
        Column(Modifier.weight(1f)) {
            BasicText(state.title, style = typography.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            state.episode?.let {
                BasicText(
                    it,
                    style = typography.meta.copy(color = VelvetColors.fg2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        PhoneCircleIconButton(
            RemixIcon.Lock,
            stringResource(R.string.player_lock),
            actions.controls::onLock,
            Modifier.testTag("player:lock"),
        )
        PanelButton(
            RemixIcon.Captions,
            R.string.player_subtitles,
            PlayerPanel.Subtitles,
            on = state.subtitleLabel != PlayerUiState.SUBTITLES_OFF,
            actions,
        )
        PanelButton(RemixIcon.Audio, R.string.player_audio, PlayerPanel.Audio, on = false, actions)
        PanelButton(RemixIcon.More, R.string.player_more, PlayerPanel.Menu, on = state.stats != null, actions)
    }
}

@Composable
private fun PanelButton(
    icon: RemixIcon,
    @StringRes description: Int,
    panel: PlayerPanel,
    on: Boolean,
    actions: PlayerActions,
) {
    PhoneCircleIconButton(
        icon,
        stringResource(description),
        { actions.controls.onOpenPanel(panel) },
        Modifier.testTag("player:open-${panel.name.lowercase()}"),
        style = if (on) ButtonStyle.Primary else ButtonStyle.Secondary,
        active = on,
    )
}

/** Play or pause between the two jumps, or the buffering ring or the preparing note while nothing plays yet. */
@Composable
private fun Centre(state: PlayerUiState, actions: PlayerActions) {
    when (val playback = state.playback) {
        is PlaybackUi.Starting -> BufferingIndicator(playback.percent)
        is PlaybackUi.Buffering -> BufferingIndicator(playback.percent)
        PlaybackUi.Preparing -> PreparingNote()
        else -> Transport(state.isPlaying, actions)
    }
}

@Composable
private fun Transport(playing: Boolean, actions: PlayerActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(TransportGap), verticalAlignment = Alignment.CenterVertically) {
        PhoneCircleIconButton(
            RemixIcon.SeekBack,
            stringResource(R.string.player_seek_back),
            { actions.transport.onSeekBy(-SEEK_STEP_MS) },
            Modifier.testTag("player:seek-back"),
        )
        val label = stringResource(if (playing) R.string.player_pause else R.string.player_play)
        // Uta's play button: down to 91 % under the finger, with the haptic of an affirmative action.
        Pressable(
            actions.transport::onTogglePlayPause,
            Modifier.size(PlayButtonSize).testTag("player:play-pause"),
            scale = PressScale.PLAY,
            haptic = true,
            contentDescription = label,
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.fillMaxSize().background(VelvetColors.fg, VelvetShapes.circle), Alignment.Center) {
                VelvetIcon(
                    if (playing) RemixIcon.Pause else RemixIcon.Play,
                    null,
                    Modifier.size(PlayGlyph),
                    tint = VelvetColors.page,
                )
            }
        }
        PhoneCircleIconButton(
            RemixIcon.SeekForward,
            stringResource(R.string.player_seek_forward),
            { actions.transport.onSeekBy(SEEK_STEP_MS) },
            Modifier.testTag("player:seek-forward"),
        )
    }
}
