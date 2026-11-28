package codes.afk.velvet.feature.player.ui.phone

import android.content.res.Resources
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.SheetWidth
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.component.sheetDim
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.GlassStyle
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
 * the touch layer (taps, double taps and swipes, or the lock); the controls, fading on Uta's `Fade`; the moments; and
 * over everything the player's own sheet, which every menu rises on (ADR 0015, amended 2026-11-28; [FollowPanel]),
 * centred and at most [SheetWidth.OverFilm] wide in landscape so the film shows on both sides. Every piece of chrome is
 * Uta's frost over the film, the sheet included: the video is on a surface the window cannot read, so the glass blurs a
 * small copy of its latest frame ([PlayerLive.Still]) under the same darkening, recorded as the [Backdrop] it reads and
 * not drawn (the app's sheet reads the pages, which hold no film, so the player has a sheet of its own, and nothing in
 * the player raises the app's). Until there is a copy, or where the film cannot be copied, the glass is its solid
 * stand-in. [levels] are the screen's brightness and the volume that the swipes change.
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
    val treatment = rememberTreatment(look)
    val sheet = rememberSheetState()
    FollowPanel(state, actions, sheet)
    // While a sheet is up the controls under its dim read the film as it was when it rose (the owner, 2026-11-28):
    // their glass takes no new copies, and they are one picture that no new copy redraws.
    val hold = remember(sheet) { HeldFrost(sheet) }
    val held = rememberBackdrop(shared = true)
    val chromeGlass = if (hold.holding) held.takeIf { glass != null } else glass
    val chrome = remember(chromeGlass) { PhoneChrome(chromeGlass) }
    CompositionLocalProvider(LocalSheet provides sheet) {
        Box(modifier.fillMaxSize().background(Color.Black).testTag("screen:player")) {
            live.Video(state.tuning.fit, Modifier.fillMaxSize())
            // What the glass reads, recorded and not drawn: the sheet and the rest of the glass stand outside it, so
            // none of them is in what it reads. Under the sheet it is dimmed as the screen is, so the sheet's glass
            // frosts the stage dimmed under it (its words keep their contrast over a bright film). The copy of the
            // film is a layer of its own: a new copy, twelve a second, draws again that layer alone, and not this box,
            // whose every change, as large as the screen, would have the whole window drawn again.
            Box(Modifier.fillMaxSize().graphicsLayer().backdropSource(picture, shown = false).sheetDim(sheet)) {
                live.Still(look.glass, Modifier.fillMaxSize().graphicsLayer())
                Darkening(state, look, treatment)
            }
            if (state.pip) {
                SubtitleOverlay(live, state.subtitleStyle, FormFactor.Phone, clearance = 0.dp, scale = windowScale())
                return@Box
            }
            if (hold.holding) HeldFilm(state, live, look, treatment, hold, held, sheet)
            Darkening(state, look, treatment)
            val clearance = if (look.controls) SubtitleClearance else 0.dp
            SubtitleOverlay(live, state.subtitleStyle, FormFactor.Phone, clearance)
            // A touch on the film usually brings glass: its first copy of the film is taken as the finger comes down.
            TouchLayer(state, levels, actions, glass, onFingerDown = live::prepareStill)
            Appearing(Unit.takeIf { look.controls }, Feels.Fade) { _, shown ->
                PhoneControls(
                    state,
                    live,
                    actions,
                    chrome,
                    Modifier.graphicsLayer {
                        alpha = shown()
                        compositingStrategy =
                            if (hold.share > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    },
                )
            }
            Moments(state, look, live, actions, glass)
            SheetHost(sheet, glass, widest = SheetWidth.OverFilm, glass = GlassStyle.SheetOverFilm)
        }
    }
}

/** The share of the controls' frost that is held ([heldShare]), read from the player's [sheet] as it moves. */
@Stable
private class HeldFrost(sheet: SheetState) {
    private val shareState = derivedStateOf { heldShare(sheet.isOpen, sheet.risen) }

    /** Read while drawing: it changes every frame the sheet moves. */
    val share: Float
        get() = shareState.value

    /** Whether the controls read the held frame at all: from the moment a sheet opens until it is down. */
    val holding: Boolean by derivedStateOf { shareState.value > 0f }

    /** Whether the live film shows through the held frame: as the sheet goes down. */
    val following: Boolean by derivedStateOf { shareState.value < 1f }
}

/**
 * What the controls' glass reads while a sheet holds it: the frame the film showed as the sheet rose
 * ([PlayerLive.HeldStill], a picture of its own), under the same darkening and the sheet's dim as the film's own
 * backdrop, recorded and not drawn. While the sheet stands it holds nothing that changes, so no new copy of the film
 * redraws it or the glass that reads it; as the sheet goes down the live film comes back under the held frame, which
 * fades as the sheet lowers.
 */
@Composable
private fun HeldFilm(
    state: PlayerUiState,
    live: PlayerLive,
    look: PhoneLook,
    treatment: Treatment,
    hold: HeldFrost,
    backdrop: Backdrop,
    sheet: SheetState,
) {
    Box(Modifier.fillMaxSize().graphicsLayer().backdropSource(backdrop, shown = false).sheetDim(sheet)) {
        if (hold.following) live.Still(look.glass, Modifier.fillMaxSize().graphicsLayer())
        live.HeldStill(Modifier.fillMaxSize().graphicsLayer { alpha = hold.share })
        Darkening(state, look, treatment)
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
@Immutable private class Treatment(val dim: State<Float>, val controls: State<Float>)

@Composable
private fun rememberTreatment(look: PhoneLook): Treatment {
    val dim = animateFloatAsState(look.dim, Feels.Fade.progress(), label = "dim")
    val controls = animateFloatAsState(if (look.controls) 1f else 0f, Feels.Fade.progress(), label = "shade")
    return remember(dim, controls) { Treatment(dim, controls) }
}

/**
 * What darkens the film: the title's art while it starts, the dim behind a moment's card (`.pl.dim`) and the soft
 * shades that keep the words readable, darker at the top and foot while the controls are up. Drawn twice, the same:
 * over the video on screen, and over its copy for the glass.
 */
@Composable
private fun BoxScope.Darkening(state: PlayerUiState, look: PhoneLook, treatment: Treatment) {
    Appearing(state.starting?.backdrop?.takeIf { look.moment == Moment.Starting }, Feels.Fade) { art, shown ->
        StartArt(art, Modifier.graphicsLayer { alpha = shown() })
    }
    Box(Modifier.fillMaxSize().shades(treatment))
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

private fun Modifier.shades(treatment: Treatment): Modifier = drawWithCache {
    val up = Brush.verticalGradient(*ControlsShade)
    val quiet = Brush.verticalGradient(*QuietShade)
    onDrawBehind {
        val dimmed by treatment.dim
        val shown by treatment.controls
        if (dimmed > 0f) drawRect(Color.Black.copy(alpha = dimmed))
        if (shown < 1f) drawRect(quiet, alpha = 1f - shown)
        if (shown > 0f) drawRect(up, alpha = shown)
    }
}
