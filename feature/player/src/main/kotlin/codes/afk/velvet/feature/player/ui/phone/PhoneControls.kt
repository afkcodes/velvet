package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import codes.afk.velvet.core.designsystem.component.Spinner
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.PictureText
import codes.afk.velvet.core.designsystem.hanji.inkLift
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.motion.PressScale
import codes.afk.velvet.core.designsystem.phone.MinimumTouchTarget
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.touchTarget
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SEEK_STEP_MS
import codes.afk.velvet.feature.player.Waiting
import codes.afk.velvet.feature.player.ui.PlayerScrims
import codes.afk.velvet.feature.player.waiting
import java.util.Locale

/** The top row's circles: 44 across, glyph 22 (`.pp-top`, `.pu-top`). */
internal val TopButton = 44.dp
private val TopGlyph = 22.dp

/**
 * The 2 dp a 44 dp circle's 48 dp target adds each side. The rows' padding and gaps are the mock's less this, so the
 * circles and the words stand where the mock puts them.
 */
internal val TopBleed = (MinimumTouchTarget - TopButton) / 2

/** The same for the 44 dp pills, laid out 48 tall. */
private val PillBleed = (MinimumTouchTarget - TopButton) / 2

/**
 * Where the controls stand: the mocks' numbers held sideways (`phone-player`, 915 x 412) and upright (`phone-upright`,
 * 412 x 915).
 */
private class PhoneLayout(
    /** The top row: this far down, this far in at each side, its parts this far apart. */
    val top: Dp,
    val edge: Dp,
    val topGap: Dp,
    /** The transport: its jumps and Pause across, their glyphs, and how far apart. */
    val jump: Dp,
    val jumpGlyph: Dp,
    val play: Dp,
    val playGlyph: Dp,
    val transportGap: Dp,
    /** How far above the screen's middle the transport's middle stands (sideways `translate(-50%, -56%)`). */
    val transportLift: Dp,
    /** The deck at the foot: this far in at each side and up from the foot. */
    val deckSide: Dp,
    val deckFoot: Dp,
    /** From the seek bar's room to the options under it. */
    val optionsAbove: Dp,
)

/** `.pp`: top row 20 down and 40 in, 14 apart; jumps 56 (28), Pause 72 (32), 40 apart; deck 40 in and 16 up. */
private val Sideways =
    PhoneLayout(
        top = 20.dp,
        edge = 40.dp,
        topGap = 14.dp,
        jump = 56.dp,
        jumpGlyph = 28.dp,
        play = 72.dp,
        playGlyph = 32.dp,
        transportGap = 40.dp,
        transportLift = (72f * .06f).dp,
        deckSide = 40.dp,
        deckFoot = 16.dp - PillBleed,
        // The seek row is 40 tall about its middle (the times' 23), 14 over the pills drawn 44 in their 48.
        optionsAbove = 14.dp - (40.dp - 23.dp) / 2 - PillBleed,
    )

/** `.pu`: top row 44 down and 16 in, 12 apart; jumps 52 (28), Pause 64 (28), 30 apart; deck 20 in and 36 up. */
private val Upright =
    PhoneLayout(
        top = 44.dp,
        edge = 16.dp,
        topGap = 12.dp,
        jump = 52.dp,
        jumpGlyph = 28.dp,
        play = 64.dp,
        playGlyph = 28.dp,
        transportGap = 30.dp,
        transportLift = 0.dp,
        deckSide = 20.dp,
        deckFoot = 36.dp,
        // 26 from the bar to the controls; the bar is drawn 10 down its 24 dp room.
        optionsAbove = 26.dp - 10.dp,
    )

/** How far up the screen the controls' foot reaches sideways: subtitles and the moments' pills stay above it. */
internal val ControlsFoot = 106.dp

/** And held upright: the times over the bar. */
internal val UprightControlsFoot = 160.dp

/** Whether the window is taller than it is wide: the phone held upright. */
@Composable
internal fun isUpright(): Boolean {
    val window = LocalWindowInfo.current.containerSize
    return window.height > window.width
}

/**
 * The controls over the picture: back, the title with what plays in formats, picture-in-picture (where the device has
 * it) and the lock along the top; the two jumps and Pause in the middle; the seek bar and its times, and the options at
 * the foot. Sideways (`phone-player`) they stand over the film under light scrims, the options a row of pills; upright
 * (`phone-upright`) the film is in the middle of black, and the options are five labelled controls with their values.
 * Over the film every control carries its own dark. While a menu is up they are away ([PhoneLook.controls]).
 */
@Composable
internal fun PhoneControls(
    state: PlayerUiState,
    live: PlayerLive,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
) {
    val upright = isUpright()
    val layout = if (upright) Upright else Sideways
    Box(modifier.fillMaxSize().testTag("player:controls")) {
        if (!upright) PlayerScrims(FormFactor.Phone, foot = true)
        TopRow(state, actions, layout, upright)
        Transport(state, actions, layout)
        Column(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = layout.deckSide, end = layout.deckSide, bottom = layout.deckFoot),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PhoneScrubber(
                live,
                state.chapters.list,
                state.isPlaying,
                actions.transport::onScrubStart,
                actions.transport::onScrubEnd,
                upright,
                Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(layout.optionsAbove))
            if (upright) UprightOptions(state, actions) else OptionsBar(state, actions)
        }
    }
}

@Composable
private fun TopRow(state: PlayerUiState, actions: PlayerActions, layout: PhoneLayout, upright: Boolean) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    val headline = state.headline
    val title = headline?.title ?: state.title
    val formats = remember(headline, state.about) { formatsLine(headline?.subtitle, state.about?.badges) }
    Row(
        Modifier.fillMaxWidth()
            .padding(start = layout.edge - TopBleed, end = layout.edge - TopBleed, top = layout.top - TopBleed),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BackButton(actions)
        Column(Modifier.weight(1f).padding(horizontal = layout.topGap - TopBleed)) {
            if (upright) {
                BasicText(title, style = type.playerTitle, color = { colors.onScrim }, maxLines = 1)
                formats?.let {
                    BasicText(
                        it,
                        style = type.playerFormatsUpright,
                        color = { colors.onScrim.copy(alpha = UPRIGHT_FORMATS_ALPHA) },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                PictureText(title, type.playerTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                formats?.let {
                    PictureText(
                        tight(it),
                        type.playerFormats,
                        Modifier.padding(top = FormatsAbove),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        EndButtons(actions, layout.topGap)
    }
}

/** `.pu-top .s`: the formats at 80 % of the words' ink, on black. */
private const val UPRIGHT_FORMATS_ALPHA = .8f

/** `.pp-top .s`: 2 under the title. */
private val FormatsAbove = 2.dp

/**
 * What plays, as the top row says it under the title, uppercase in DM Mono: an episode's series and number, then the
 * release's formats ("SEVERANCE · S2, E3 · 4K · DOLBY VISION · ATMOS"); a film's formats alone. Null with neither.
 */
internal fun formatsLine(episode: String?, badges: List<String>?): String? =
    listOfNotNull(episode, badges?.takeIf { it.isNotEmpty() }?.joinToString(SEPARATOR))
        .takeIf { it.isNotEmpty() }
        ?.joinToString(SEPARATOR)
        ?.uppercase(Locale.ROOT)

private const val SEPARATOR = " · "

/**
 * [line] with its separators drawn close (sideways, `.sep`: a dot 6 from each word), where DM Mono's spaces would set
 * them a whole figure apart: the spaces beside each dot are drawn narrower.
 */
private fun tight(line: String): AnnotatedString = buildAnnotatedString {
    append(line)
    var at = line.indexOf(SEPARATOR)
    while (at >= 0) {
        addStyle(TightSpace, at, at + 1)
        addStyle(TightSpace, at + SEPARATOR.length - 1, at + SEPARATOR.length)
        at = line.indexOf(SEPARATOR, at + SEPARATOR.length)
    }
}

/** A space beside a separator, narrower by .29 em: the dot stands 6 from each word, as `.sep`'s margins put it. */
private val TightSpace = SpanStyle(letterSpacing = (-0.29).em)

/** Picture-in-picture (where the device has it) and the lock, at the top row's end, [gap] apart. */
@Composable
private fun EndButtons(actions: PlayerActions, gap: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap - TopBleed * 2)) {
        actions.window?.let { window ->
            TopCircle(VelvetGlyph.PictureInPicture, R.string.player_pip, window::onPictureInPicture, "player:pip")
        }
        TopCircle(VelvetGlyph.Lock, R.string.player_lock, actions.controls::onLock, "player:lock")
    }
}

@Composable
private fun TopCircle(icon: VelvetGlyph, description: Int, onClick: () -> Unit, tag: String) {
    CircleButton(
        icon,
        stringResource(description),
        onClick,
        Modifier.testTag(tag),
        kind = ButtonKind.Over,
        diameter = TopButton,
        glyph = TopGlyph,
    )
}

/**
 * The top row's Back (44, a 48 dp target), also on its own over the moments that keep the controls away (`.backonly`).
 */
@Composable
internal fun BackButton(actions: PlayerActions, modifier: Modifier = Modifier) {
    CircleButton(
        VelvetGlyph.ChevronLeft,
        stringResource(R.string.player_back),
        actions.leave::onBack,
        modifier.testTag("player:back"),
        kind = ButtonKind.Over,
        diameter = TopButton,
        glyph = TopGlyph,
    )
}

/** Where the moments' Back stands: where the top row's does, sideways or [upright]. */
internal fun Modifier.backPlace(upright: Boolean): Modifier {
    val layout = if (upright) Upright else Sideways
    return padding(start = layout.edge - TopBleed, top = layout.top - TopBleed)
}

/**
 * Back 10 seconds, play or pause (the ink button, standing out of the film), forward 10 seconds, about the screen's
 * middle (upright, the film's); while the film waits (getting ready, or for data), play's place is the wait's disc.
 */
@Composable
private fun BoxScope.Transport(state: PlayerUiState, actions: PlayerActions, layout: PhoneLayout) {
    val waiting = state.waiting
    Row(
        Modifier.align(Alignment.Center).offset(y = -layout.transportLift),
        horizontalArrangement = Arrangement.spacedBy(layout.transportGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircleButton(
            VelvetGlyph.Replay10,
            stringResource(R.string.player_seek_back),
            { actions.transport.onSeekBy(-SEEK_STEP_MS) },
            Modifier.testTag("player:seek-back"),
            kind = ButtonKind.Over,
            diameter = layout.jump,
            glyph = layout.jumpGlyph,
        )
        val label = stringResource(if (state.isPlaying) R.string.player_pause else R.string.player_play)
        if (waiting != null) {
            BufferDisc(
                waiting,
                layout.play,
                Modifier.pressable(
                        actions.transport::onTogglePlayPause,
                        scale = PressScale.PLAY,
                        haptic = true,
                        contentDescription = label,
                    )
                    .testTag("player:play-pause"),
            )
        } else {
            CircleButton(
                if (state.isPlaying) VelvetGlyph.Pause else VelvetGlyph.Play,
                label,
                actions.transport::onTogglePlayPause,
                Modifier.inkLift().testTag("player:play-pause"),
                kind = ButtonKind.Primary,
                diameter = layout.play,
                glyph = layout.playGlyph,
                haptic = true,
            )
        }
        CircleButton(
            VelvetGlyph.Forward10,
            stringResource(R.string.player_seek_forward),
            { actions.transport.onSeekBy(SEEK_STEP_MS) },
            Modifier.testTag("player:seek-forward"),
            kind = ButtonKind.Over,
            diameter = layout.jump,
            glyph = layout.jumpGlyph,
        )
    }
}

/**
 * The film waits, on a disc of [size] of its own dark: for data, the buffer's fill in the accent's ring and in figures;
 * while the release is being resolved, with nothing to count yet, the spinner in the accent, where play's glyph stands.
 */
@Composable
internal fun BufferDisc(waiting: Waiting, size: Dp, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    val ring =
        if (waiting is Waiting.Buffer) {
            Modifier.ring(RingSpec.buffer(size), colors) { waiting.percent / PERCENT }
        } else {
            Modifier
        }
    Box(modifier.touchTarget().size(size).overFill().then(ring), Alignment.Center) {
        when (waiting) {
            is Waiting.Buffer ->
                BasicText(
                    "${waiting.percent}%",
                    Modifier.testTag(WAITING_TAG),
                    style = VelvetTheme.type.mono,
                    color = { colors.onScrim },
                )
            Waiting.Release -> Spinner(Modifier.testTag(WAITING_TAG), size = size * GLYPH_SHARE, color = colors.accent)
        }
    }
}

private const val PERCENT = 100f
private const val WAITING_TAG = "player:waiting"

/** Play's glyph across its circle (`.pp-play`: 32 in 72), where the spinner turns in its place. */
private const val GLYPH_SHARE = 32f / 72f
