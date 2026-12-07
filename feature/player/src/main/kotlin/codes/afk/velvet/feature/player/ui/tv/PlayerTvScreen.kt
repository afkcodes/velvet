package codes.afk.velvet.feature.player.ui.tv

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.ProvideTitleTint
import codes.afk.velvet.core.designsystem.focus.rememberTitleTint
import codes.afk.velvet.core.designsystem.hanji.PictureText
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.StageTheme
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.rememberHaloArt
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerPanel
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.SEEK_STEP_MS
import codes.afk.velvet.feature.player.TvKeyAction
import codes.afk.velvet.feature.player.tvKeyAction
import codes.afk.velvet.feature.player.ui.PlayerScrims
import codes.afk.velvet.feature.player.ui.SubtitleOverlay
import codes.afk.velvet.feature.player.ui.fading
import codes.afk.velvet.feature.player.ui.rememberSeekReads

// The TV mock (`tv-player`, 960 x 540): the title 36 from the top and 48 in; the deck 48 in from each side and 36 up,
// its chapter's chip 12 over the seek row and the buttons 20 under it.
private val TitleTop = 36.dp
private val TitleGap = 4.dp
private val DeckFoot = 36.dp
private val ChipBelow = 12.dp
private val RowAbove = 20.dp

/** While the controls are up, subtitles that keep clear of them stand at least this far up, over the deck. */
private val SubtitleClearance = DeckTop + VelvetSpacing.s2

/**
 * The player on TV, driven by the remote. With the controls hidden every key shows them, Left and Right seek and OK
 * plays and pauses ([tvKeyAction]); with them shown the arrows move between the buttons, holding OK on a jump goes to
 * the previous or next chapter, and Up from the buttons reaches the seek bar, which Left and Right move ([TvSeekRow]).
 * Up with the controls hidden goes to the buttons that open the subtitles, the audio, the chapters, the playback info
 * and the sources. Back lets a scrub go, then closes the panel, then the controls, then leaves (the route handles it).
 * Focus is explicit: on Play when the controls appear, on the screen itself when they go.
 */
@Composable
internal fun PlayerTvScreen(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    val wantTracks = remember { WantTracks() }
    val panelOpen = state.panel != PlayerPanel.None
    val controlsShown = state.controlsVisible
    val targets = remember { FocusTargets() }
    val root = targets.root
    ControlsFocus(state, wantTracks, targets)
    // The player is a stage: dark on every paper. Focus takes the title's colour from its picture.
    StageTheme {
        ProvideTitleTint(rememberTitleTint(state.art, rememberHaloArt(state.art))) {
            Box(
                modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("screen:player")
                    .focusRequester(root)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (val action = tvKeyAction(event.key, controlsShown, panelOpen)) {
                            null -> {
                                if (controlsShown && !panelOpen) actions.controls.onInteraction()
                                false
                            }
                            else -> {
                                wantTracks.value = action == TvKeyAction.ShowControlsOnTracks
                                handle(action, actions)
                                true
                            }
                        }
                    }
                    .focusable()
            ) {
                Box(Modifier.fillMaxSize().backLeavesFocusWhereItIs()) {
                    live.Video(state.tuning.fit, Modifier.fillMaxSize())
                    SubtitleOverlay(
                        live,
                        state.subtitleStyle,
                        FormFactor.Tv,
                        clearance = if (controlsShown) SubtitleClearance else 0.dp,
                    )
                    FadingControls(controlsShown) { fade -> TvControls(state, live, actions, targets, fade) }
                    Overlays(state, actions, targets)
                    TvSources(state, actions)
                }
            }
        }
    }
}

/**
 * The controls while [shown], fading in and out over `VelvetMotion`'s quick glide. Their fade is drawn at an alpha with
 * no offscreen buffer (each part takes it), so showing or hiding them costs the film nothing; at rest they are drawn as
 * they are. Gone, they leave the screen.
 */
@Composable
private fun FadingControls(shown: Boolean, content: @Composable (Modifier) -> Unit) {
    val fade = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(shown) {
        fade.animateTo(
            if (shown) 1f else 0f,
            tween(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing),
        )
    }
    val there by remember { derivedStateOf { fade.value > 0f } }
    if (there) content(Modifier.fading { fade.value })
}

/**
 * Compose takes the remote's Back as a move of focus out of the focused control's group ([FocusDirection.Exit]), and
 * the screen itself, which holds focus while the controls are hidden, is a parent that can take it: Back would only
 * move focus onto the screen, eaten there, and the system would never see the press. Focus never leaves what is on the
 * screen that way, so every Back goes on to the route's handler (or an open panel's); focus sent to the screen when the
 * controls go is not a Back and still moves.
 */
private fun Modifier.backLeavesFocusWhereItIs(): Modifier = focusProperties {
    onExit = { if (requestedFocusDirection == FocusDirection.Exit) cancelFocusChange() }
}
    .focusGroup()

private fun handle(action: TvKeyAction, actions: PlayerActions) {
    when (action) {
        TvKeyAction.SeekBack -> actions.transport.onSeekBy(-SEEK_STEP_MS)
        TvKeyAction.SeekForward -> actions.transport.onSeekBy(SEEK_STEP_MS)
        TvKeyAction.TogglePlay -> actions.transport.onTogglePlayPause()
        TvKeyAction.ShowControls,
        TvKeyAction.ShowControlsOnTracks -> Unit
    }
    // Every key is a touch: it shows the controls and starts the wait to hide them again.
    actions.controls.onInteraction()
}

/** Where focus goes when the controls appear: the track buttons after Up, Play otherwise. */
@Stable
private class WantTracks {
    var value by mutableStateOf(false)
}

/**
 * The places focus is sent to: the screen itself, Play and the first of the track buttons; the button that opens the
 * sources (the bottom row's, or the failure's "Choose another release" while that stands in its place); the seek bar,
 * which Up from any of the buttons reaches (spatial search would take a nearer middle over the bar's: the step down's
 * offer, the stats); and the step down's offer, which Up from the seek bar reaches.
 */
@Stable
internal class FocusTargets {
    val root = FocusRequester()
    val play = FocusRequester()
    val tracks = FocusRequester()
    val sources = FocusRequester()
    val seekBar = FocusRequester()
    val stepDown = FocusRequester()
}

/**
 * What the chapter line says while one of the transport's chapter buttons has focus: what it does (a string's id). Null
 * while none of them has.
 */
@Stable
internal class ChapterHint {
    @get:StringRes var text: Int? by mutableStateOf(null)
}

/** The panel that was open last, whose button focus goes back to. Plain: an effect writes it. */
private class LastPanel(var panel: PlayerPanel = PlayerPanel.None)

/**
 * Focus follows the controls: onto Play (or the track buttons after Up) when they appear or a failure is over, onto the
 * screen when they go, and back onto the button that opened the sources when their panel closes. A failure takes focus
 * itself, onto its first button.
 */
@Composable
private fun ControlsFocus(state: PlayerUiState, wantTracks: WantTracks, targets: FocusTargets) {
    val controlsShown = state.controlsVisible
    val failed = state.playback is PlaybackUi.Failed
    val last = remember { LastPanel() }
    LaunchedEffect(controlsShown, state.panel, failed) {
        val closed = last.panel
        last.panel = state.panel
        when {
            state.panel != PlayerPanel.None -> Unit
            closed == PlayerPanel.Sources -> {
                // A frame later, when the panel has let focus go.
                withFrameNanos {}
                targets.sources.requestFocus()
            }
            failed -> Unit
            controlsShown -> {
                (if (wantTracks.value) targets.tracks else targets.play).requestFocus()
                wantTracks.value = false
            }
            else -> targets.root.requestFocus()
        }
    }
}

@Composable
private fun TvControls(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    targets: FocusTargets,
    modifier: Modifier = Modifier,
) {
    val failed = state.playback is PlaybackUi.Failed
    val hint = remember { ChapterHint() }
    // The bar, its times and the chapter's chip read the same position, and where the remote holds the bar.
    val reads = rememberSeekReads(live, state.chapters.list)
    Box(modifier.fillMaxSize().testTag("player:controls")) {
        PlayerScrims(FormFactor.Tv, foot = !failed)
        Title(state, Modifier.align(Alignment.TopStart).padding(start = PanelEdge, top = TitleTop))
        if (!failed) {
            Column(
                Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = PanelEdge, end = PanelEdge, bottom = DeckFoot)
            ) {
                if (state.chapters.list.isNotEmpty()) {
                    TvChapterChip(state.chapters, hint, reads)
                    Spacer(Modifier.height(ChipBelow))
                }
                TvSeekRow(
                    reads,
                    actions.transport,
                    targets.seekBar,
                    up = targets.stepDown.takeIf { state.stepDown?.offered == true },
                )
                Spacer(Modifier.height(RowAbove))
                TvBottomRow(state, actions, targets, hint)
            }
        }
    }
}

/** The title and, for an episode, its line ("S1 · E4 · Twice Born"): free words on the film, with their soft shadow. */
@Composable
private fun Title(state: PlayerUiState, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    Column(modifier, verticalArrangement = Arrangement.spacedBy(TitleGap)) {
        PictureText(state.title, type.playerTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        state.episode?.let { PictureText(it, type.meta, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}
