package codes.afk.velvet.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetMotion
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.StatRow
import codes.afk.velvet.feature.player.StatSection
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch

private val RingSize = 56.dp
private val RingStroke = 4.dp
private val StatLabelWidth = 96.dp
private val StatsWidth = 404.dp

/** The failure's panel: room for Try again and "Choose another release" side by side, at Hanji's button size. */
private val ErrorWidth = 420.dp
private val Ring = 2.dp
private val Hairline = 1.dp

/** How far one press of Up or Down moves the stats: about four of their lines. */
private val StatsScrollStep = 96.dp
private val Glide = tween<Float>(VelvetMotion.FastMillis, easing = VelvetMotion.standardEasing)
private const val FULL_CIRCLE = 360f
private const val TOP = -90f
private const val PERCENT = 100f
private const val RING_TRACK_ALPHA = .2f

/**
 * "Buffering 42%": a ring that fills in the accent with the percentage (it shows progress, it does not spin), and the
 * number, on the dark a control over the film carries.
 */
@Composable
internal fun BufferingIndicator(percent: Int, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Column(
        modifier
            .overFill(VelvetRadius.lg)
            .padding(horizontal = VelvetSpacing.s6, vertical = VelvetSpacing.s4)
            .testTag("player:buffering"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s3),
    ) {
        Canvas(Modifier.size(RingSize)) {
            val stroke = Stroke(RingStroke.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2f
            val arc = Size(size.width - stroke.width, size.height - stroke.width)
            val track = colors.onScrim.copy(alpha = RING_TRACK_ALPHA)
            drawArc(track, 0f, FULL_CIRCLE, false, Offset(inset, inset), arc, style = stroke)
            drawArc(
                colors.accent,
                TOP,
                FULL_CIRCLE * percent / PERCENT,
                false,
                Offset(inset, inset),
                arc,
                style = stroke,
            )
        }
        BasicText(
            stringResource(R.string.player_buffering, percent),
            style = VelvetTheme.type.body,
            color = { colors.onScrim },
        )
    }
}

/** The words for each way playback can fail: a title and what to do. */
@StringRes
private fun FailureKind.title(): Int =
    when (this) {
        FailureKind.Network -> R.string.player_error_network_title
        FailureKind.LinkExpired,
        FailureKind.FileMissing,
        FailureKind.SourceUnavailable,
        FailureKind.OnlyPlaceholders -> R.string.player_error_source_title
        FailureKind.CorruptMedia -> R.string.player_error_corrupt_title
        FailureKind.UnsupportedFormat -> R.string.player_error_unsupported_title
        FailureKind.DecoderFailure -> R.string.player_error_decoder_title
        FailureKind.Unknown -> R.string.player_error_unknown_title
    }

@StringRes
private fun FailureKind.body(): Int =
    when (this) {
        FailureKind.Network -> R.string.player_error_network_body
        FailureKind.LinkExpired,
        FailureKind.FileMissing,
        FailureKind.SourceUnavailable -> R.string.player_error_source_body
        FailureKind.CorruptMedia -> R.string.player_error_corrupt_body
        FailureKind.UnsupportedFormat -> R.string.player_error_unsupported_body
        FailureKind.DecoderFailure -> R.string.player_error_decoder_body
        FailureKind.OnlyPlaceholders -> R.string.player_error_placeholders_body
        FailureKind.Unknown -> R.string.player_error_unknown_body
    }

/**
 * What went wrong and what to do, on a panel of Hanji's surface: Try again where the same release may well work, and
 * always Choose another release ([another], its requester). The first button takes focus.
 */
@Composable
internal fun ErrorPanel(
    kind: FailureKind,
    onRetry: () -> Unit,
    onChooseAnother: () -> Unit,
    another: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(
        modifier.width(ErrorWidth).tvPanel(colors).padding(VelvetSpacing.s6).testTag("player:error"),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s3),
    ) {
        BasicText(stringResource(kind.title()), style = type.title, color = { colors.fg })
        BasicText(stringResource(kind.body()), style = type.story, color = { colors.fgDim })
        ErrorButtons(kind, onRetry, onChooseAnother, another)
    }
}

@Composable
private fun ErrorButtons(
    kind: FailureKind,
    onRetry: () -> Unit,
    onChooseAnother: () -> Unit,
    another: FocusRequester,
) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) { (if (kind.canRetry) retry else another).requestFocus() }
    val choose = stringResource(R.string.player_streams)
    Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.s2)) {
        val chooseModifier = Modifier.focusRequester(another).testTag("player:another")
        if (kind.canRetry) {
            TvPillButton(
                stringResource(R.string.player_retry),
                onRetry,
                Modifier.focusRequester(retry).testTag("player:retry"),
                kind = ButtonKind.Primary,
            )
            TvPillButton(choose, onChooseAnother, chooseModifier, icon = VelvetGlyph.Layers)
        } else {
            TvPillButton(choose, onChooseAnother, chooseModifier, kind = ButtonKind.Primary, icon = VelvetGlyph.Layers)
        }
    }
}

/**
 * The saved place, offered while the film waits on it: "Resume from 43:22" (the ink button, the one action) or "Start
 * over", each carrying its own dark over the film.
 */
@Composable
internal fun ResumePill(
    positionLabel: String,
    onResume: () -> Unit,
    onStartOver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.testTag("player:resume"),
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvPillButton(
            stringResource(R.string.player_resume_from, positionLabel),
            onResume,
            Modifier.testTag("player:resume-from"),
            kind = ButtonKind.Primary,
            icon = VelvetGlyph.Play,
        )
        TvPillButton(
            stringResource(R.string.player_start_over),
            onStartOver,
            Modifier.testTag("player:start-over"),
            kind = ButtonKind.Over,
            icon = VelvetGlyph.Replay10,
        )
    }
}

/**
 * The stats on TV: their sections under their names, each line a label and its value in DM Mono, on a panel of Hanji's
 * surface as tall as the caller's room that scrolls inside itself. It takes focus from the buttons under it (Up): then
 * Up and Down scroll it, and it takes TV focus where there is no picture (the lighter surface in the accent's ring);
 * Down past its end, Left and Right go on to the buttons, so focus is never trapped.
 */
@Composable
internal fun StatsOverlay(sections: ImmutableList<StatSection>, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val step = with(LocalDensity.current) { StatsScrollStep.toPx() }
    var focused by remember { mutableStateOf(false) }
    Column(
        modifier
            .width(StatsWidth)
            .background(if (focused) colors.focusSurface else colors.surface2, VelvetShapes.lg)
            .border(if (focused) Ring else Hairline, if (focused) colors.accent else colors.line, VelvetShapes.lg)
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                event.scrolls(scroll) { direction -> scope.launch { scroll.animateScrollBy(direction * step, Glide) } }
            }
            .focusable()
            .verticalScroll(scroll)
            .padding(VelvetSpacing.s4)
            .testTag("player:stats"),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.s1),
    ) {
        PanelTitle(stringResource(R.string.player_info))
        sections.forEach { section ->
            key(section.name) {
                BasicText(
                    section.name.uppercase(),
                    Modifier.padding(top = VelvetSpacing.s2),
                    style = type.smallEyebrow,
                    color = { colors.fgDim },
                )
                section.rows.forEach { row -> key(row.label) { TvStatRow(row) } }
            }
        }
    }
}

@Composable
private fun TvStatRow(row: StatRow) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.s3)) {
        BasicText(row.label, Modifier.width(StatLabelWidth), style = type.sub, color = { colors.fgDim })
        BasicText(
            row.value,
            style = type.mono,
            color = { colors.fg },
            overflow = TextOverflow.Ellipsis,
            maxLines = row.maxLines,
        )
    }
}

/**
 * Up and Down move the stats a step that way ([scrollBy] with -1 or 1) while there is more of them that way; at an end
 * the key is not theirs, so focus moves on. Every other key goes by.
 */
private fun KeyEvent.scrolls(scroll: ScrollState, scrollBy: (Float) -> Unit): Boolean {
    val direction =
        when (key) {
            Key.DirectionDown -> 1f.takeIf { scroll.canScrollForward }
            Key.DirectionUp -> (-1f).takeIf { scroll.canScrollBackward }
            else -> null
        } ?: return false
    if (type == KeyEventType.KeyDown) scrollBy(direction)
    return true
}

/** While the release is being resolved and the first buffer fills: "Getting ready", in a note over the film. */
@Composable
internal fun PreparingNote(modifier: Modifier = Modifier) {
    TvNote(stringResource(R.string.player_preparing), modifier)
}
