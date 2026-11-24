package codes.afk.velvet.feature.player.ui.phone

import android.content.res.Resources
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ui.SubtitleOverlay
import kotlin.math.min

/** While the controls are up, subtitles that keep clear of them stand at least this far up: 8 above their foot. */
private val SubtitleClearance = ControlsFoot + 8.dp

/**
 * The player on the phone, full screen in landscape, to the owner's mock (`player.html`, `player2-body.html`).
 *
 * In layers: the video and what darkens it (the start's art, the dim behind a moment, the soft shades); the subtitles;
 * the touch layer (taps, double taps and swipes, or the lock); the controls, fading on Uta's `Fade`; the moments; the
 * side panels from the right (on `Nav`) and the popovers rising over their button (on `Snap`). Every piece of chrome is
 * Uta's frost over the film: the video is on a surface the window cannot read, so the glass blurs a small copy of its
 * latest frame ([PlayerLive.Still]) under the same darkening, recorded as the [Backdrop] it reads and not drawn. Until
 * there is a copy, or where the film cannot be copied, the glass is its solid stand-in. [levels] are the screen's
 * brightness and the volume that the swipes change.
 *
 * In the picture-in-picture window there is the film and its subtitles alone, as small as the window is against the
 * screen: no chrome, no moment, no glass, and no copy of the film for it.
 */
@Composable
internal fun PlayerPhoneScreen(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    levels: LevelControls,
    modifier: Modifier = Modifier,
) {
    val look = remember(state) { phoneLookOf(state) }
    // Every piece of glass over the film shares one blur of it: the film changes 12 times a second under up to a dozen.
    val picture = rememberBackdrop(shared = true)
    val glass = picture.takeIf { live.stillReady || look.moment == Moment.Starting }
    val anchors = remember { OptionAnchors() }
    val chrome = remember(glass) { PhoneChrome(glass, anchors) }
    val treatment = rememberTreatment(state.panel.isSidePanel, look)
    Box(modifier.fillMaxSize().background(Color.Black).testTag("screen:player")) {
        live.Video(state.tuning.fit, Modifier.fillMaxSize())
        // A layer of its own, so a new copy of the film records only this, not the screen around it.
        Box(Modifier.fillMaxSize().graphicsLayer().backdropSource(picture, shown = false)) {
            live.Still(look.glass, Modifier.fillMaxSize())
            Darkening(state, look, treatment, underPanels = true)
        }
        if (state.pip) {
            SubtitleOverlay(live, state.subtitleStyle, FormFactor.Phone, clearance = 0.dp, scale = windowScale())
            return@Box
        }
        Darkening(state, look, treatment, underPanels = false)
        val clearance = if (look.controls) SubtitleClearance else 0.dp
        SubtitleOverlay(live, state.subtitleStyle, FormFactor.Phone, clearance)
        // A touch on the film usually brings glass: its first copy of the film is taken as the finger comes down.
        TouchLayer(state, levels, actions, glass, onFingerDown = live::prepareStill)
        Appearing(Unit.takeIf { look.controls }, Feels.Fade) { _, shown ->
            PhoneControls(state, live, actions, chrome, Modifier.graphicsLayer { alpha = shown() })
        }
        Moments(state, look, live, actions, glass)
        PanelDim(treatment)
        SidePanels(state, actions, glass)
        Popovers(state, actions, glass, chrome.anchors)
    }
}

/**
 * How small the picture-in-picture window is against the full screen the player had: its height over the screen's short
 * side, so the subtitles shrink with the picture and keep their place on it.
 */
@Composable
private fun windowScale(): Float {
    val window = LocalWindowInfo.current.containerSize.height.toFloat()
    val screen = Resources.getSystem().displayMetrics.let { min(it.widthPixels, it.heightPixels) }.toFloat()
    return if (screen > 0f) (window / screen).coerceIn(MIN_WINDOW_SCALE, 1f) else 1f
}

/** Smaller than this and the window's subtitles could not be read at all. */
private const val MIN_WINDOW_SCALE = .2f

/** How far each darkening stands, each moving on its own spring and read while drawing. */
@Immutable private class Treatment(val dim: State<Float>, val controls: State<Float>, val panel: State<Float>)

@Composable
private fun rememberTreatment(sidePanel: Boolean, look: PhoneLook): Treatment {
    val dim = animateFloatAsState(look.dim, Feels.Fade.progress(), label = "dim")
    val controls = animateFloatAsState(if (look.controls) 1f else 0f, Feels.Fade.progress(), label = "shade")
    val panel = animateFloatAsState(if (sidePanel) PANEL_DIM else 0f, Feels.Nav.progress(), label = "pdim")
    return remember(dim, controls, panel) { Treatment(dim, controls, panel) }
}

/**
 * What darkens the film: the title's art while it starts, the dim behind a moment's card (`.pl.dim`) and the soft
 * shades that keep the words readable, darker at the top and foot while the controls are up. Drawn twice, the same:
 * over the video on screen, and over its copy for the glass, which also takes the side panel's dim ([underPanels]) that
 * the screen draws over the controls instead.
 */
@Composable
private fun BoxScope.Darkening(state: PlayerUiState, look: PhoneLook, treatment: Treatment, underPanels: Boolean) {
    Appearing(state.starting?.backdrop?.takeIf { look.moment == Moment.Starting }, Feels.Fade) { art, shown ->
        StartArt(art, Modifier.graphicsLayer { alpha = shown() })
    }
    Box(Modifier.fillMaxSize().shades(treatment, underPanels))
}

// `.shade` under the controls: black .55 at the top, clear from 30 % to 55 %, .72 at the foot. Under a moment
// (`hidectl`): clear to 60 %, .45 at the foot.
private val ControlsShade =
    arrayOf(
        0f to Color.Black.copy(alpha = .55f),
        .3f to Color.Transparent,
        .55f to Color.Transparent,
        1f to Color.Black.copy(alpha = .72f),
    )
private val QuietShade =
    arrayOf(0f to Color.Transparent, .6f to Color.Transparent, 1f to Color.Black.copy(alpha = .45f))

private fun Modifier.shades(treatment: Treatment, underPanels: Boolean): Modifier = drawWithCache {
    val up = Brush.verticalGradient(*ControlsShade)
    val quiet = Brush.verticalGradient(*QuietShade)
    onDrawBehind {
        val dimmed by treatment.dim
        val shown by treatment.controls
        if (dimmed > 0f) drawRect(Color.Black.copy(alpha = dimmed))
        if (shown < 1f) drawRect(quiet, alpha = 1f - shown)
        if (shown > 0f) drawRect(up, alpha = shown)
        if (underPanels) dimFor(treatment)
    }
}

private fun DrawScope.dimFor(treatment: Treatment) {
    val panel = treatment.panel.value
    if (panel > 0f) drawRect(Color.Black.copy(alpha = panel))
}

/** `.pdim`: while a side panel is open the whole stage under it is dimmed, black at 45 %, on the panel's spring. */
@Composable
private fun BoxScope.PanelDim(treatment: Treatment) {
    Box(Modifier.matchParentSize().drawWithCache { onDrawBehind { dimFor(treatment) } })
}

private const val PANEL_DIM = .45f
