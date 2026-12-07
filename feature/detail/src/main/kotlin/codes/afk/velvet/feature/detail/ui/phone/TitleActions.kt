package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.LastBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.hanji.ProgressBar
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.touchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.sources.NothingLine
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.PlayStatus
import codes.afk.velvet.feature.detail.PlayUi
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.TitleAction

// The phone title mock's `.pt-acts` and `.pt-resume`: the buttons 18 under the hero, 20 in, 10 apart, Play 52 tall and
// as wide as it may be, My List a 52 dp circle with a 24 dp glyph; what Play plays 12 under them, a 96 dp bar 10 before
// its words.
internal val PageSide = 20.dp
private val ActionsTop = 18.dp
private val ActionGap = 10.dp
private val ListCircle = 52.dp
private val ListGlyph = 24.dp
private val UnderTop = 12.dp
private val UnderGap = 10.dp
private val UnderBar = 96.dp
private val DotSize = 3.dp
private const val DOT_INK = .6f

/**
 * `.pt-acts`: Play, Hanji's ink button as wide as it may be (looking, the spinner in its glyph's place; with nothing to
 * play, a quiet button that asks again), and My List beside it.
 */
@Composable
internal fun TitleActions(page: DetailUiState.Loaded, actions: DetailActions, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().padding(start = PageSide, end = PageSide, top = ActionsTop),
        horizontalArrangement = Arrangement.spacedBy(ActionGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayButton(page.play, actions, Modifier.weight(1f).testTag("btn:play"))
        CircleButton(
            if (page.onMyList) VelvetGlyph.Check else VelvetGlyph.Plus,
            stringResource(if (page.onMyList) R.string.detail_remove_from_list else R.string.detail_add_to_list),
            { actions.onAction(TitleAction.ToggleMyList) },
            Modifier.testTag("btn:list"),
            kind = ButtonKind.Secondary,
            diameter = ListCircle,
            glyph = ListGlyph,
            active = page.onMyList,
        )
    }
}

@Composable
private fun PlayButton(play: PlayUi?, actions: DetailActions, modifier: Modifier = Modifier) {
    val status = play?.status
    when {
        play == null || status == PlayStatus.NothingToPlay ->
            PillButton(
                stringResource(R.string.detail_nothing_to_play),
                actions::onRetry,
                modifier,
                kind = ButtonKind.Secondary,
                size = ButtonSize.Large,
            )
        status is PlayStatus.Finding ->
            PillButton(
                if (status.slow) stringResource(R.string.detail_still_looking) else play.label,
                onClick = {},
                modifier = modifier,
                kind = ButtonKind.Primary,
                size = ButtonSize.Large,
                icon = VelvetGlyph.Play,
                busy = true,
            )
        else ->
            PillButton(
                play.label,
                actions::onPlay,
                modifier,
                kind = ButtonKind.Primary,
                size = ButtonSize.Large,
                icon = VelvetGlyph.Play,
                value = play.episode,
                haptic = true,
            )
    }
}

/**
 * `.pt-resume`: how far in on the accent's bar and what Play plays ("1 h 12 min left"), then, when "⋯" offers
 * [startOver], the same Start over as a text action in the accent's words; with nothing to play, that and Try again.
 * Nothing is cut short: what Play plays wraps, and when Start over does not fit after it on its first line it takes the
 * next line, under the words ([ResumeLine]).
 */
@Composable
internal fun UnderPlay(
    play: PlayUi,
    startOver: TitleAction.StartOver?,
    actions: DetailActions,
    modifier: Modifier = Modifier,
) {
    val side = modifier.padding(start = PageSide, end = PageSide)
    if (play.status == PlayStatus.NothingToPlay) {
        NothingLine(actions::onRetry, side.padding(top = UnderTop))
        return
    }
    val line = play.line ?: return
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val action = startOver?.takeIf { play.progress != null }
    Layout(
        content = {
            play.progress?.let { progress -> ProgressBar({ progress }, Modifier.layoutId(BAR).width(UnderBar)) }
            BasicText(line, Modifier.layoutId(WORDS), style = type.sub, color = { colors.fgDim })
            if (action != null) {
                Dot(colors.fgDim, Modifier.layoutId(DOT))
                BasicText(
                    stringResource(R.string.detail_start_over),
                    Modifier.layoutId(ACTION)
                        .testTag("btn:start-over")
                        .pressable({ actions.onAction(action) })
                        .touchTarget(Alignment.CenterStart),
                    style = type.action,
                    color = { colors.accentText },
                )
            }
        },
        modifier = side,
        measurePolicy = ResumeLine,
    )
}

private const val BAR = "bar"
private const val WORDS = "words"
private const val DOT = "dot"
private const val ACTION = "action"

/**
 * Lays out [UnderPlay]: the bar, then the words, free to wrap; when the words, the dot and Start over fit on one line,
 * Start over ends it, on the words' baseline, and otherwise it is the next line under the words, without the dot. The
 * bar and the dot sit on the middle of the words' first line, 12 under Play.
 *
 * Start over is laid out as a 48 dp target, its words at the start of it. The target may reach past this line into the
 * gaps around it, which take no touch: up towards Play's foot (on one line the words come down as far as that needs,
 * about 4 dp at the viewer's usual size) and down into the 16 over Play picks, never onto either.
 */
private object ResumeLine : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val width = constraints.maxWidth
        val gap = UnderGap.roundToPx()
        val bar = measurables.find { it.layoutId == BAR }?.measure(Constraints(maxWidth = width))
        val lead = if (bar == null) 0 else bar.width + gap
        val room = (width - lead).coerceAtLeast(0)
        val end = lineEnd(measurables, room, gap)
        val toMeasure = measurables.first { it.layoutId == WORDS }
        val shared = end?.takeIf { toMeasure.maxIntrinsicWidth(Constraints.Infinity) <= room - it.width }
        val words = Words(toMeasure.measure(Constraints(maxWidth = room - (shared?.width ?: 0))))
        val under = UnderTop.roundToPx()
        val top = if (shared == null) under else maxOf(under, shared.baseline - words.baseline)
        val height = top + words.placeable.height + if (end != null && shared == null) words.step else 0
        return layout(width, height.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            bar?.placeRelative(0, top + (words.step - bar.height) / 2)
            words.placeable.placeRelative(lead, top)
            when {
                shared != null -> with(shared) { placeAfter(words, lead + words.placeable.width + gap, top) }
                end != null ->
                    end.action.placeRelative(lead, top + words.placeable.height + words.baseline - end.baseline)
            }
        }
    }

    private fun lineEnd(measurables: List<Measurable>, room: Int, gap: Int): LineEnd? {
        val action = measurables.find { it.layoutId == ACTION } ?: return null
        val dot = measurables.first { it.layoutId == DOT }.measure(Constraints())
        return LineEnd(action.measure(Constraints(maxWidth = room)), dot, gap)
    }
}

/** What Play plays, laid out: its first [baseline], and [step], one line of it however many it takes. */
private class Words(val placeable: Placeable) {
    val baseline = placeable[FirstBaseline]
    val step = baseline + placeable.height - placeable[LastBaseline]
}

/** Start over and the dot before it, as they end a line: [width] counts the gaps either side of the dot. */
private class LineEnd(val action: Placeable, val dot: Placeable, private val gap: Int) {
    val width = gap + dot.width + gap + action.width
    val baseline = action[FirstBaseline]

    /** After [words] on their line at [top], the dot at [x] on the middle of it and Start over on its baseline. */
    fun Placeable.PlacementScope.placeAfter(words: Words, x: Int, top: Int) {
        dot.placeRelative(x, top + (words.step - dot.height) / 2)
        action.placeRelative(x + dot.width + gap, top + words.baseline - baseline)
    }
}

@Composable
private fun Dot(ink: Color, modifier: Modifier = Modifier) {
    Spacer(modifier.size(DotSize).drawBehind { drawCircle(ink, alpha = DOT_INK) })
}

/** Hairlines over and under what this draws, across it (Hanji's List rows: `border-top`, `border-bottom`). */
internal fun Modifier.hairlines(color: Color): Modifier = drawBehind {
    val line = 1.dp.toPx()
    drawLine(color, Offset(0f, line / 2f), Offset(size.width, line / 2f), line)
    drawLine(color, Offset(0f, size.height - line / 2f), Offset(size.width, size.height - line / 2f), line)
}
