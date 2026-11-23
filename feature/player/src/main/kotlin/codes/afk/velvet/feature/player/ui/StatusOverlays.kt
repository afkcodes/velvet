package codes.afk.velvet.feature.player.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.fog.glassOverVideo
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.theme.FormFactor
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.StatRow
import kotlinx.collections.immutable.ImmutableList

private val RingSize = 56.dp
private val RingStroke = 4.dp
private val StatLabelWidth = 96.dp
private val PanelWidth = 340.dp
private const val FULL_CIRCLE = 360f
private const val TOP = -90f
private const val PERCENT = 100f

/** "Buffering 42%": a ring that fills with the percentage, and the number. It does not spin: it shows progress. */
@Composable
internal fun BufferingIndicator(percent: Int, modifier: Modifier = Modifier) {
    val tint = VelvetColors.fg
    Column(
        modifier
            .glassOverVideo()
            .padding(horizontal = VelvetSpacing.xl, vertical = VelvetSpacing.lg)
            .testTag("player:buffering"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
    ) {
        Canvas(Modifier.size(RingSize)) {
            val stroke = Stroke(RingStroke.toPx(), cap = StrokeCap.Round)
            val inset = stroke.width / 2f
            val arc = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(Color.White.copy(alpha = 0.2f), 0f, FULL_CIRCLE, false, Offset(inset, inset), arc, style = stroke)
            drawArc(tint, TOP, FULL_CIRCLE * percent / PERCENT, false, Offset(inset, inset), arc, style = stroke)
        }
        BasicText(stringResource(R.string.player_buffering, percent), style = VelvetTheme.typography.cardTitle)
    }
}

/** The words for each way playback can fail: a title and what to do. */
@StringRes
private fun FailureKind.title(): Int =
    when (this) {
        FailureKind.Network -> R.string.player_error_network_title
        FailureKind.LinkExpired,
        FailureKind.FileMissing,
        FailureKind.SourceUnavailable -> R.string.player_error_source_title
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
        FailureKind.Unknown -> R.string.player_error_unknown_body
    }

/**
 * What went wrong and what to do: Try again where the same release may well work, and always Choose another release. On
 * TV the first button takes focus.
 */
@Composable
internal fun ErrorPanel(
    kind: FailureKind,
    formFactor: FormFactor,
    onRetry: () -> Unit,
    onChooseAnother: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.width(PanelWidth).glassOverVideo().padding(VelvetSpacing.xl).testTag("player:error"),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
    ) {
        BasicText(stringResource(kind.title()), style = VelvetTheme.typography.sectionTitle)
        BasicText(stringResource(kind.body()), style = VelvetTheme.typography.body.copy(color = VelvetColors.fg))
        ErrorButtons(kind, formFactor, onRetry, onChooseAnother)
    }
}

@Composable
private fun ErrorButtons(kind: FailureKind, formFactor: FormFactor, onRetry: () -> Unit, onChooseAnother: () -> Unit) {
    val first = remember { FocusRequester() }
    LaunchedEffect(formFactor) { if (formFactor == FormFactor.Tv) first.requestFocus() }
    val retry = stringResource(R.string.player_retry)
    val another = stringResource(R.string.player_streams)
    Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
        val firstModifier = Modifier.focusRequester(first)
        if (formFactor == FormFactor.Tv) {
            if (kind.canRetry) {
                TvButton(retry, onRetry, firstModifier.testTag("player:retry"), ButtonStyle.Primary)
                TvButton(another, onChooseAnother, Modifier.testTag("player:another"))
            } else {
                TvButton(another, onChooseAnother, firstModifier.testTag("player:another"), ButtonStyle.Primary)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(VelvetSpacing.sm)) {
                if (kind.canRetry) {
                    PhoneButton(
                        retry,
                        onRetry,
                        Modifier.width(PanelWidth - VelvetSpacing.xl * 2).testTag("player:retry"),
                        ButtonStyle.Primary,
                    )
                }
                PhoneButton(
                    another,
                    onChooseAnother,
                    Modifier.width(PanelWidth - VelvetSpacing.xl * 2).testTag("player:another"),
                    if (kind.canRetry) ButtonStyle.Secondary else ButtonStyle.Primary,
                )
            }
        }
    }
}

/** The saved place, offered while the film waits on it: "Resume from 43:22" or "Start over". */
@Composable
internal fun ResumePill(
    positionLabel: String,
    formFactor: FormFactor,
    onResume: () -> Unit,
    onStartOver: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resume = stringResource(R.string.player_resume_from, positionLabel)
    val startOver = stringResource(R.string.player_start_over)
    Row(
        modifier.glassOverVideo(VelvetShapes.pill).padding(VelvetSpacing.sm).testTag("player:resume"),
        horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (formFactor == FormFactor.Tv) {
            TvButton(resume, onResume, Modifier.testTag("player:resume-from"), ButtonStyle.Primary)
            TvButton(startOver, onStartOver, Modifier.testTag("player:start-over"))
        } else {
            PhoneButton(resume, onResume, Modifier.testTag("player:resume-from"), ButtonStyle.Primary)
            PhoneButton(startOver, onStartOver, Modifier.testTag("player:start-over"))
        }
    }
}

/** A line of the stats overlay is a label and its value. */
@Composable
internal fun StatsOverlay(
    rows: ImmutableList<StatRow>,
    modifier: Modifier = Modifier,
) {
    val typography = VelvetTheme.typography
    Column(
        modifier
            .width(PanelWidth + VelvetSpacing.xxl * 2)
            .glassOverVideo()
            .padding(VelvetSpacing.lg)
            .testTag("player:stats"),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.xs),
    ) {
        BasicText(stringResource(R.string.player_info).uppercase(), style = typography.eyebrow)
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
                BasicText(row.label, Modifier.width(StatLabelWidth), style = typography.meta)
                BasicText(row.value, style = typography.meta)
            }
        }
    }
}

/** Placeholder content while the release is being resolved and the first buffer fills. */
@Composable
internal fun PreparingNote(modifier: Modifier = Modifier) {
    Box(
        modifier.glassOverVideo(VelvetShapes.pill).padding(horizontal = VelvetSpacing.xl, vertical = VelvetSpacing.md)
    ) {
        BasicText(stringResource(R.string.player_preparing), style = VelvetTheme.typography.cardTitle)
    }
}
