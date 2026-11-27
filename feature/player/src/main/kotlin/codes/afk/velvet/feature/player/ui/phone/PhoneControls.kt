package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.GlassCircleButton
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SEEK_STEP_MS

// `.ptop`: 18 from the top, 44 from the left and 32 from the right, its parts 14 apart; picture-in-picture and the lock
// 10 apart at its end (`.ptop .r`).
internal val TopRowTop = 18.dp
internal val EdgeStart = 44.dp
internal val EdgeEnd = 32.dp
private val TopGap = 14.dp
private val TopEndGap = 10.dp
internal val TopButton = 40.dp
internal val TopGlyph = 21.dp

/**
 * The 4 dp a 40 dp button's 48 dp target adds each side. The top row's padding and gaps are the mock's less this, so
 * the circles and the words stand where the mock puts them.
 */
internal val TopBleed = (MinimumTouchTarget - TopButton) / 2

// `.pmid`: centred 178 from the top; the jumps 56 (glyph 28), play 76 (glyph 36), 44 apart.
private val TransportCentre = 178.dp
private val JumpSize = 56.dp
private val JumpGlyph = 28.dp
internal val PlaySize = 76.dp
private val PlayGlyph = 36.dp
private val TransportGap = 44.dp

// `.pbot`: 44 in from each side and 12 up from the bottom; the bar 12 below the scrub bar.
private val BottomSide = 44.dp
private val BottomFoot = 12.dp
private val BarAbove = 12.dp

/** How far up the screen the controls' bottom reaches: subtitles, the skip pill and the up-next card stay above it. */
internal val ControlsFoot = 112.dp

/** What the controls' glass reads and where the bar's buttons stand, for the popovers that rise over them. */
@Stable internal class PhoneChrome(val picture: Backdrop?, val anchors: OptionAnchors)

/**
 * The controls over the picture (the mock's `player.html`): back, the title, picture-in-picture (where the device has
 * it) and the lock along the top (those two stepping aside while a popover is open); the two jumps and play in the
 * middle (stepping aside too); the times, the scrub bar and the options bar at the foot. Every button is glass over the
 * picture.
 */
@Composable
internal fun PhoneControls(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    chrome: PhoneChrome,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().testTag("player:controls")) {
        TopRow(state, actions, chrome.picture)
        Appearing(Unit.takeIf { !state.panel.isPopover }, Feels.Fade) { _, shown ->
            Transport(state, actions, chrome.picture, Modifier.graphicsLayer { alpha = shown() })
        }
        Column(
            Modifier.align(Alignment.BottomCenter).padding(start = BottomSide, end = BottomSide, bottom = BottomFoot),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PhoneScrubber(
                live,
                state.chapters.list,
                actions.transport::onScrubStart,
                actions.transport::onScrubEnd,
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(BarAbove))
            OptionsBar(state, actions, chrome.picture, chrome.anchors)
        }
    }
}

@Composable
private fun TopRow(state: PlayerUiState, actions: PlayerActions, picture: Backdrop?) {
    val typography = VelvetTheme.typography.player
    val headline = state.headline
    Row(
        Modifier.fillMaxWidth()
            .padding(start = EdgeStart - TopBleed, end = EdgeEnd - TopBleed, top = TopRowTop - TopBleed),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(actions, picture)
        // The title's own 4 dp above and below keep it where it stood when it is taller than the 48 dp buttons.
        Column(Modifier.weight(1f).padding(horizontal = TopGap - TopBleed, vertical = TopBleed)) {
            BasicText(
                headline?.title ?: state.title,
                style = typography.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            headline?.subtitle?.let {
                BasicText(it, style = typography.subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        EndButtons(state, actions, picture)
    }
}

/**
 * Picture-in-picture (where the device has it) and the lock, at the top row's end. While a popover is open they step
 * aside as the transport does, fading on `Feels.Fade`, so a tall popover (More with the chapters) never meets them, and
 * come back when it goes. They keep their place, so the title never moves; meanwhile the popover's scrim takes the
 * touches and they are left out of what is read aloud.
 */
@Composable
private fun EndButtons(state: PlayerUiState, actions: PlayerActions, picture: Backdrop?) {
    val aside = state.panel.isPopover
    val shown = animateFloatAsState(if (aside) 0f else 1f, Feels.Fade.progress(), label = "ends")
    Row(
        Modifier.graphicsLayer { alpha = shown.value }.then(if (aside) Modifier.clearAndSetSemantics {} else Modifier),
        horizontalArrangement = Arrangement.spacedBy(TopEndGap - TopBleed * 2),
    ) {
        actions.window?.let { window ->
            GlassCircleButton(
                RemixIcon.PictureInPicture,
                stringResource(R.string.player_pip),
                window::onPictureInPicture,
                picture,
                Modifier.testTag("player:pip"),
                diameter = TopButton,
                glyph = TopGlyph,
            )
        }
        GlassCircleButton(
            RemixIcon.Lock,
            stringResource(R.string.player_lock),
            actions.controls::onLock,
            picture,
            Modifier.testTag("player:lock"),
            diameter = TopButton,
            glyph = TopGlyph,
        )
    }
}

/**
 * The top row's Back (`.gcirc` 40, a 48 dp target), also on its own over the moments that keep the controls away
 * (`.backonly`).
 */
@Composable
internal fun BackButton(actions: PlayerActions, picture: Backdrop?, modifier: Modifier = Modifier) {
    GlassCircleButton(
        RemixIcon.ChevronLeft,
        stringResource(R.string.player_back),
        actions.leave::onBack,
        picture,
        modifier.testTag("player:back"),
        diameter = TopButton,
        glyph = TopGlyph,
    )
}

/** Back 10 seconds, play or pause, forward 10 seconds; while the film waits for data, play shows the buffer's ring. */
@Composable
private fun Transport(state: PlayerUiState, actions: PlayerActions, picture: Backdrop?, modifier: Modifier = Modifier) {
    val buffering = (state.playback as? PlaybackUi.Buffering)?.percent
    Box(modifier.fillMaxWidth().offset(y = TransportCentre - PlaySize / 2), Alignment.TopCenter) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(TransportGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassCircleButton(
                RemixIcon.Replay10,
                stringResource(R.string.player_seek_back),
                { actions.transport.onSeekBy(-SEEK_STEP_MS) },
                picture,
                Modifier.testTag("player:seek-back"),
                diameter = JumpSize,
                glyph = JumpGlyph,
            )
            GlassCircleButton(
                if (state.isPlaying) RemixIcon.Pause else RemixIcon.Play,
                stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play),
                actions.transport::onTogglePlayPause,
                picture,
                Modifier.testTag("player:play-pause"),
                haptic = true,
                diameter = PlaySize,
                glyph = PlayGlyph,
                scale = PressScale.PLAY,
                content = buffering?.let { percent -> { BufferRing(percent) } },
            )
            GlassCircleButton(
                RemixIcon.Forward10,
                stringResource(R.string.player_seek_forward),
                { actions.transport.onSeekBy(SEEK_STEP_MS) },
                picture,
                Modifier.testTag("player:seek-forward"),
                diameter = JumpSize,
                glyph = JumpGlyph,
            )
        }
    }
}

/** The buffer's ring and its fill in figures, inside a 76 dp circle of glass (`.buffering`). */
@Composable
internal fun BufferRing(percent: Int) {
    Box(Modifier.size(PlaySize).ring(RingSpec.Buffer) { percent / PERCENT }, Alignment.Center) {
        BasicText("$percent%", style = VelvetTheme.typography.player.bufferPercent)
    }
}

private const val PERCENT = 100f
