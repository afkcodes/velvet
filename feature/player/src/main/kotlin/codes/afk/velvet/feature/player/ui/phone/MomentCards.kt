package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.FrostPill
import codes.afk.velvet.core.designsystem.phone.LightPill
import codes.afk.velvet.core.designsystem.phone.PillSize
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ResumePrompt
import codes.afk.velvet.feature.player.StillWatchingUi
import java.util.Locale

// `.choice`: 480 wide and centred; the heading 8 below the kicker, the line 8 below it (450 at most), the pills 20
// below that and 12 apart. The pills are laid out in 48 dp (46 drawn, at the foot of the card, so the 2 dp go above).
internal val CardWidth = 480.dp
private val LineMax = 450.dp
internal val HeadingAbove = 8.dp
private val PillsAbove = 20.dp
private val PillGap = 12.dp

// `.choice::before`: a pool of black at 60 % fading to nothing, 110 past the card above and below and 190 to the sides.
private val PoolTall = 110.dp
private val PoolWide = 190.dp
private val Pool = Color.Black.copy(alpha = .6f)

/**
 * A centred card of choices over the dimmed picture (the mock's `.choice`): its words are centred and a soft dark pool
 * behind them keeps them readable on any frame. [content] is the card's own words and pills.
 */
@Composable
internal fun ChoiceCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.widthIn(max = CardWidth).pool(),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** `radial-gradient(closest-side, black .6, clear)` over the card grown by the pool's reach: an ellipse of shade. */
private fun Modifier.pool(): Modifier = drawWithCache {
    val wide = size.width / 2f + PoolWide.toPx()
    val tall = size.height / 2f + PoolTall.toPx()
    val shade = Brush.radialGradient(0f to Pool, 1f to Color.Transparent, center = size.center, radius = tall)
    onDrawBehind {
        scale(wide / tall, 1f, pivot = center) {
            drawRect(shade, Offset(center.x - tall, center.y - tall), Size(tall * 2f, tall * 2f))
        }
    }
}

/** A card's kicker ("SEVERANCE · S2, E3"), uppercase. */
@Composable
internal fun Kicker(text: String) {
    BasicText(text.uppercase(Locale.ROOT), style = VelvetTheme.typography.eyebrow)
}

/** A card's heading, 24/29 bold, and the line under it, 14/20 in secondary text. */
@Composable
internal fun ColumnScope.Heading(title: String, line: String?) {
    val typography = VelvetTheme.typography.player
    BasicText(title, style = typography.momentTitle.copy(textAlign = TextAlign.Center))
    line?.let {
        Spacer(Modifier.height(HeadingAbove))
        BasicText(
            it,
            Modifier.widthIn(max = LineMax),
            style = typography.momentBody.copy(textAlign = TextAlign.Center),
        )
    }
}

/** The card's two ways on, 20 below its words. */
@Composable
internal fun Pills(content: @Composable () -> Unit) {
    Row(
        Modifier.padding(top = PillsAbove - PillSize.Large.bleed),
        horizontalArrangement = Arrangement.spacedBy(PillGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

/**
 * Resume (the mock's `pl-resume`): the film waits on its saved frame, dimmed, with the series and episode, the title,
 * how far in the viewer stopped, and the two ways in.
 */
@Composable
internal fun ResumeCard(
    prompt: ResumePrompt,
    actions: PlayerActions,
    picture: Backdrop?,
    modifier: Modifier = Modifier,
) {
    ChoiceCard(modifier.testTag("player:resume")) {
        prompt.kicker?.let {
            Kicker(it)
            Spacer(Modifier.height(HeadingAbove))
        }
        Heading(prompt.heading, prompt.stopped)
        Pills {
            LightPill(
                stringResource(R.string.player_resume_from, prompt.position),
                actions.transport::onResume,
                Modifier.testTag("player:resume-from"),
                icon = VelvetGlyph.Play,
            )
            FrostPill(
                stringResource(R.string.player_start_over),
                actions.transport::onStartOver,
                picture,
                Modifier.testTag("player:start-over"),
                icon = VelvetGlyph.Replay10,
            )
        }
    }
}

/**
 * "Still watching?" (the mock's `pl-still`): after three episodes with no touch, the player paused before the next.
 * Keep watching plays it; I'm done leaves, the film paused where it is.
 */
@Composable
internal fun StillWatchingCard(
    still: StillWatchingUi,
    actions: PlayerActions,
    picture: Backdrop?,
    modifier: Modifier = Modifier,
) {
    ChoiceCard(modifier.testTag("player:still-watching")) {
        Kicker(stringResource(R.string.player_in_a_row, countWord(still.episodesInARow)))
        Spacer(Modifier.height(HeadingAbove))
        Heading(
            stringResource(R.string.player_still_watching, still.series),
            stringResource(R.string.player_paused_before, still.nextTitle),
        )
        Pills {
            LightPill(
                stringResource(R.string.player_keep_watching),
                actions.moments::onKeepWatching,
                Modifier.testTag("player:keep-watching"),
                icon = VelvetGlyph.Play,
            )
            FrostPill(
                stringResource(R.string.player_done),
                {
                    actions.moments.onStopWatching()
                    actions.leave.onBack()
                },
                picture,
                Modifier.testTag("player:done"),
            )
        }
    }
}

/** The warning over a failed release's card: the solid glyph, 30 dp, in Bone. */
@Composable
internal fun WarningGlyph() {
    VelvetIcon(VelvetGlyph.Warning, null, Modifier.size(WarningSize), active = true, tint = VelvetColors.fg)
}

private val WarningSize = 30.dp

/** "Three", as the kicker over "Still watching?" says how many episodes; numbers past ten as figures. */
internal fun countWord(count: Int): String = CountWords.getOrNull(count) ?: count.toString()

private val CountWords = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")

/** Space for the moments' Back, which stands where the top row's does. */
internal fun Modifier.backPlace(): Modifier = padding(start = EdgeStart - TopBleed, top = TopRowTop - TopBleed)
