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
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ResumePrompt
import codes.afk.velvet.feature.player.StillWatchingUi
import java.util.Locale

// `.choice`: 480 wide and centred; the heading 8 below the kicker, the line 8 below it (450 at most), the pills 20
// below that and 12 apart. The pills are Hanji's 44, laid out in 48 dp at the foot of the card (the 4 dp go above).
internal val CardWidth = 480.dp
private val LineMax = 450.dp
internal val HeadingAbove = 8.dp

/** What a 44 dp pill's 48 dp target adds, all above it. */
internal val PillRoom = 4.dp
private val PillsAbove = 20.dp - PillRoom
private val PillGap = 12.dp

// `.choice::before`: a pool of the scrim at 60 % fading to nothing, 110 past the card above and below and 190 to the
// sides.
private val PoolTall = 110.dp
private val PoolWide = 190.dp
private const val POOL_ALPHA = .6f

/**
 * A centred card of choices over the dimmed picture (the mock's `.choice`): its words are centred and a soft dark pool
 * behind them keeps them readable on any frame. [content] is the card's own words and pills.
 */
@Composable
internal fun ChoiceCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scrim = VelvetTheme.colors.scrim
    Column(
        modifier.widthIn(max = CardWidth).pool(scrim.copy(alpha = POOL_ALPHA)),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** `radial-gradient(closest-side, black .6, clear)` over the card grown by the pool's reach: an ellipse of shade. */
private fun Modifier.pool(pool: Color): Modifier = drawWithCache {
    val wide = size.width / 2f + PoolWide.toPx()
    val tall = size.height / 2f + PoolTall.toPx()
    val shade = Brush.radialGradient(0f to pool, 1f to Color.Transparent, center = size.center, radius = tall)
    onDrawBehind {
        scale(wide / tall, 1f, pivot = center) {
            drawRect(shade, Offset(center.x - tall, center.y - tall), Size(tall * 2f, tall * 2f))
        }
    }
}

/** A card's kicker ("SEVERANCE · S2, E3"), uppercase, in the quieter ink. */
@Composable
internal fun Kicker(text: String) {
    val ink = VelvetTheme.colors.fgDim
    BasicText(text.uppercase(Locale.ROOT), style = VelvetTheme.type.eyebrow, color = { ink })
}

/** A card's heading (Hanji's title, 22/26 bold) and the line under it in the quieter ink, centred. */
@Composable
internal fun ColumnScope.Heading(title: String, line: String?) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    BasicText(title, style = type.title.copy(textAlign = TextAlign.Center), color = { colors.fg })
    line?.let {
        Spacer(Modifier.height(HeadingAbove))
        BasicText(
            it,
            Modifier.widthIn(max = LineMax),
            style = type.story.copy(textAlign = TextAlign.Center),
            color = { colors.fgDim },
        )
    }
}

/** The card's two ways on, 20 below its words. */
@Composable
internal fun Pills(content: @Composable () -> Unit) {
    Row(
        Modifier.padding(top = PillsAbove),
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
internal fun ResumeCard(prompt: ResumePrompt, actions: PlayerActions, modifier: Modifier = Modifier) {
    ChoiceCard(modifier.testTag("player:resume")) {
        prompt.kicker?.let {
            Kicker(it)
            Spacer(Modifier.height(HeadingAbove))
        }
        Heading(prompt.heading, prompt.stopped)
        Pills {
            InkPill(
                stringResource(R.string.player_resume_from, prompt.position),
                actions.transport::onResume,
                "player:resume-from",
                icon = VelvetGlyph.Play,
            )
            OverPill(
                stringResource(R.string.player_start_over),
                actions.transport::onStartOver,
                "player:start-over",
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
internal fun StillWatchingCard(still: StillWatchingUi, actions: PlayerActions, modifier: Modifier = Modifier) {
    ChoiceCard(modifier.testTag("player:still-watching")) {
        Kicker(stringResource(R.string.player_in_a_row, countWord(still.episodesInARow)))
        Spacer(Modifier.height(HeadingAbove))
        Heading(
            stringResource(R.string.player_still_watching, still.series),
            stringResource(R.string.player_paused_before, still.nextTitle),
        )
        Pills {
            InkPill(
                stringResource(R.string.player_keep_watching),
                actions.moments::onKeepWatching,
                "player:keep-watching",
                icon = VelvetGlyph.Play,
            )
            OverPill(
                stringResource(R.string.player_done),
                {
                    actions.moments.onStopWatching()
                    actions.leave.onBack()
                },
                "player:done",
            )
        }
    }
}

/** The warning over a failed release's card: the solid glyph, 30 dp, in the warning's own colour. */
@Composable
internal fun WarningGlyph() {
    VelvetIcon(
        VelvetGlyph.Warning,
        null,
        Modifier.size(WarningSize),
        active = true,
        tint = VelvetTheme.colors.warningText,
    )
}

/**
 * A moment's one way on over the film (Resume, Play this one): Hanji's ink pill, 44 tall, laid out in 48 for the thumb
 * with the room above it, Play's haptic under the finger.
 */
@Composable
internal fun InkPill(
    text: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
) {
    PillButton(
        text,
        onClick,
        modifier.testTag(tag),
        kind = ButtonKind.Primary,
        icon = icon,
        haptic = true,
        target = Alignment.BottomCenter,
    )
}

/** A moment's other way (Start over, Choose another): a pill carrying its own dark over the film, laid out in 48. */
@Composable
internal fun OverPill(
    text: String,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    icon: VelvetGlyph? = null,
) {
    PillButton(
        text,
        onClick,
        modifier.testTag(tag),
        kind = ButtonKind.Over,
        icon = icon,
        target = Alignment.BottomCenter,
    )
}

private val WarningSize = 30.dp

/** "Three", as the kicker over "Still watching?" says how many episodes; numbers past ten as figures. */
internal fun countWord(count: Int): String = CountWords.getOrNull(count) ?: count.toString()

private val CountWords = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten")
