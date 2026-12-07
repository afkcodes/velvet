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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.CircleButton
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.hanji.ProgressBar
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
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
 * `.pt-resume`: how far in on the accent's bar, what Play plays ("1 h 12 min left"), and where Start over is when "⋯"
 * has it ([startOver]: "Start over in ⋯"); with nothing to play, that and Try again.
 */
@Composable
internal fun UnderPlay(play: PlayUi, startOver: Boolean, actions: DetailActions, modifier: Modifier = Modifier) {
    val side = modifier.padding(start = PageSide, end = PageSide, top = UnderTop)
    if (play.status == PlayStatus.NothingToPlay) {
        NothingLine(actions::onRetry, side)
        return
    }
    val line = play.line ?: return
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type.sub
    Row(side, horizontalArrangement = Arrangement.spacedBy(UnderGap), verticalAlignment = Alignment.CenterVertically) {
        play.progress?.let { progress -> ProgressBar({ progress }, Modifier.width(UnderBar)) }
        BasicText(
            line,
            Modifier.weight(1f, fill = false),
            style = type,
            color = { colors.fgDim },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (startOver && play.progress != null) {
            Dot(colors.fgDim)
            BasicText(
                stringResource(R.string.detail_start_over_in_menu),
                style = type,
                color = { colors.fgDim },
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Dot(ink: Color) {
    Spacer(Modifier.size(DotSize).drawBehind { drawCircle(ink, alpha = DOT_INK) })
}

/** Hairlines over and under what this draws, across it (Hanji's List rows: `border-top`, `border-bottom`). */
internal fun Modifier.hairlines(color: Color): Modifier = drawBehind {
    val line = 1.dp.toPx()
    drawLine(color, Offset(0f, line / 2f), Offset(size.width, line / 2f), line)
    drawLine(color, Offset(0f, size.height - line / 2f), Offset(size.width, size.height - line / 2f), line)
}
