package codes.afk.velvet.feature.player.ui.phone

import android.content.res.Resources
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetHost
import codes.afk.velvet.core.designsystem.component.SheetPlacement
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.rememberSheetState
import codes.afk.velvet.core.designsystem.frost.GlassStyle
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.StageTheme
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.PanelAtEnd
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ui.SubtitleOverlay
import codes.afk.velvet.feature.player.ui.fading
import kotlin.math.min

/** While the controls are up, subtitles that keep clear of them stand at least this far up: 8 above their foot. */
private val SubtitleClearance = ControlsFoot + 8.dp

/**
 * The player on the phone, full screen, to the owner's mocks (`phone-player`, sideways, and `phone-upright`).
 *
 * In layers: the video and what darkens it (the start's art, the dim behind a moment); the subtitles; the touch layer
 * (taps, double taps and swipes, or the lock); the controls with their light scrims, fading on Uta's `Fade`; the
 * moments; and over everything the player's own sheet, which every menu stands on (ADR 0015, amended 2026-11-28;
 * [FollowPanel]): a panel at the right, the window's whole height, in landscape, so the film beside it stays where it
 * is; the sheet from the foot upright. While it is up the controls step away, and come back as it goes. Over the film
 * every control carries its own dark (ADR 0020): nothing reads or blurs the film, which is on a surface of its own.
 * [levels] are the screen's brightness and the volume that the swipes change.
 *
 * In the picture-in-picture window there is the film and its subtitles alone, as small as the window is against the
 * screen: no chrome and no moment.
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
    val dim = animateFloatAsState(look.dim, Feels.Fade.progress(), label = "dim")
    val sheet = rememberSheetState(GlassStyle.SheetOverFilm)
    FollowPanel(state, actions, sheet)
    // In landscape a menu's panel stands over the film's end: the subtitles keep to the film beside it.
    val beside = remember(sheet) { MenuBeside(sheet) }
    val pinch = rememberPinchZoom(live.zoom, state.tuning.fit, actions.tuning::onSetFit)
    // The picture-in-picture window has the film as its fit says, whatever the fingers were doing.
    LaunchedEffect(pinch, state.pip) { if (state.pip) pinch.drop() }
    // The player is a stage: dark on every paper.
    StageTheme {
        CompositionLocalProvider(LocalSheet provides sheet) {
            Box(modifier.fillMaxSize().background(Color.Black).testTag("screen:player")) {
                live.Video(state.tuning.fit, Modifier.fillMaxSize())
                if (state.pip) {
                    SubtitleOverlay(
                        live,
                        state.subtitleStyle,
                        FormFactor.Phone,
                        clearance = 0.dp,
                        scale = windowScale(),
                    )
                    return@Box
                }
                Darkening(state, look) { dim.value }
                val clearance = if (look.controls) SubtitleClearance else 0.dp
                SubtitleOverlay(live, state.subtitleStyle, FormFactor.Phone, clearance, beside = beside)
                TouchLayer(state, levels, actions, pinch.takeIf { look.pinches })
                Appearing(Unit.takeIf { look.controls }, Feels.Fade) { _, shown ->
                    // Going, they are already gone for a screen reader: a menu over them is all there is to read.
                    val going = !look.controls
                    PhoneControls(
                        state,
                        live,
                        actions,
                        Modifier.fading(shown).then(if (going) Modifier.clearAndSetSemantics {} else Modifier),
                    )
                }
                Moments(state, look, live, actions)
                SheetHost(sheet, backdrop = null, placement = menuPlacement())
            }
        }
    }
}

/**
 * The menus' panel at the side, as the subtitles keep beside it: how much of the film's end it covers at rest, and how
 * far in it stands now, from its edge as the sheet's state reads it (none upright: the sheet rises from the foot).
 */
@Stable
private class MenuBeside(private val sheet: SheetState) : PanelAtEnd {
    override val restPx: Float
        get() = sheet.endCoverAtRestPx

    override val shown: Float
        get() {
            val rest = sheet.endCoverAtRestPx
            return if (rest > 0f) sheet.endCoverPx / rest else 0f
        }
}

/** Where the menus stand: a panel at the side in landscape, the sheet from the foot upright. */
@Composable
private fun menuPlacement(): SheetPlacement {
    val window = LocalWindowInfo.current.containerSize
    return if (window.width > window.height) SheetPlacement.Side else SheetPlacement.Bottom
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

/**
 * What darkens the film under a moment: the title's art while it starts, and the dim behind a moment's card (`.pl.dim`)
 * at [dim], read while drawing.
 */
@Composable
private fun BoxScope.Darkening(state: PlayerUiState, look: PhoneLook, dim: () -> Float) {
    Appearing(state.starting?.backdrop?.takeIf { look.moment == Moment.Starting }, Feels.Fade) { art, shown ->
        StartArt(art, Modifier.fading(shown))
    }
    val scrim = VelvetTheme.colors.scrim
    Spacer(
        Modifier.matchParentSize().drawBehind {
            val dimmed = dim()
            if (dimmed > 0f) drawRect(scrim, alpha = dimmed)
        }
    )
}
