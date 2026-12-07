package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.hanji.PictureText
import codes.afk.velvet.core.designsystem.hanji.overFill
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetRadius
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.player.COUNTDOWN_SECONDS
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.UpNextUi
import java.util.Locale

// `.upnext`: 330 wide, 40 from the right and 26 from the bottom, Hanji's large radius, padding 12, 12 between its rows.
internal val UpNextFoot = 26.dp
private val UpNextWidth = 330.dp
private val UpNextRadius = VelvetRadius.lg
private val UpNextPad = 12.dp
private val StillWidth = 128.dp
private val StillHeight = 72.dp
private val StillShape = RoundedCornerShape(VelvetRadius.xs)
private val TitleAbove = 3.dp
private val MetaAbove = 2.dp
private val PillGap = 8.dp
private const val SECOND_MS = 1_000

/** The countdown's fill over the ink pill's left part: the scrim at 12 %, under (and over) its dark words. */
private const val COUNTDOWN_ALPHA = .12f

// `.credits`: 40 from the left and 30 from the bottom; a bar 120 x 3, 8 before the word.
internal val CreditsFoot = 30.dp
private val CreditsBar = 120.dp
private val CreditsBarHeight = 3.dp
private val CreditsGap = 8.dp

/**
 * Up next (the mock's `pl-upnext`): the next episode's still, number, title and length on a card carrying its own dark
 * while the credits roll on behind. Its Play counts down by filling from the left, one second at a time at an even pace
 * while the film plays ([counting]), and plays it at zero; Watch credits stays.
 */
@Composable
internal fun UpNextCard(card: UpNextUi, counting: Boolean, actions: PlayerActions, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type
    val colors = VelvetTheme.colors
    Column(
        modifier
            .width(UpNextWidth)
            .overFill(UpNextRadius, hairline = true)
            .padding(start = UpNextPad, top = UpNextPad, end = UpNextPad, bottom = UpNextPad)
            .testTag("player:up-next"),
        // The pills are laid out in 48 dp, their 44 drawn at its foot: the room comes out of the gap above them.
        verticalArrangement = Arrangement.spacedBy(UpNextPad - PillRoom),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(UpNextPad), verticalAlignment = Alignment.CenterVertically) {
            Image(
                rememberArtwork(card.thumbnail, StillWidth, StillHeight, arrives = true),
                null,
                Modifier.size(StillWidth, StillHeight)
                    .clip(StillShape)
                    .background(colors.surface2)
                    .border(.5.dp, colors.line, StillShape),
                contentScale = ContentScale.Crop,
            )
            Column {
                BasicText(
                    stringResource(R.string.player_up_next, card.code).uppercase(Locale.ROOT),
                    style = type.smallEyebrow,
                    color = { colors.fgDim },
                )
                Spacer(Modifier.height(TitleAbove))
                BasicText(
                    card.title,
                    style = type.cardTitle,
                    color = { colors.onScrim },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(MetaAbove))
                BasicText(metaOf(card), style = type.sub, color = { colors.fgDim }, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(PillGap)) {
            val fill = rememberCountdown(card.secondsLeft, counting)
            val countdown = colors.scrim.copy(alpha = COUNTDOWN_ALPHA)
            InkPill(
                stringResource(R.string.player_play_in, card.secondsLeft),
                actions.moments::onPlayNext,
                "player:play-next",
                Modifier.weight(1f).countdown(countdown) { fill.value },
                icon = VelvetGlyph.Play,
            )
            OverPill(
                stringResource(R.string.player_watch_credits),
                actions.moments::onWatchCredits,
                "player:watch-credits",
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun metaOf(card: UpNextUi): String {
    val same = stringResource(R.string.player_same_release)
    return listOfNotNull(card.runtime, same.takeIf { card.sameRelease }).joinToString(" · ")
}

/**
 * How much of the countdown has run, 0 to 1: with [secondsLeft] on the pill, the fill goes from where the last second
 * left it to the end of this one over a second, at an even pace (it measures time), so it is full as the next episode
 * starts. It holds while the film is paused.
 */
@Composable
private fun rememberCountdown(secondsLeft: Int, counting: Boolean): Animatable<Float, *> {
    val ran = { left: Int -> (COUNTDOWN_SECONDS - left).toFloat() / COUNTDOWN_SECONDS }
    val fill = remember { Animatable(ran(secondsLeft)) }
    LaunchedEffect(secondsLeft, counting) {
        if (counting) fill.animateTo(ran(secondsLeft - 1), tween(SECOND_MS, easing = LinearEasing))
    }
    return fill
}

/**
 * The countdown over the ink pill: its left [filled] share (0 to 1, read while drawing) in [ink], inside the pill's
 * round ends. The pill is laid out with its 4 dp of finger room above it, which this leaves bare.
 */
private fun Modifier.countdown(ink: Color, filled: () -> Float): Modifier = drawWithCache {
    val bleed = PillRoom.toPx()
    val pill = RoundRect(0f, bleed, size.width, size.height, CornerRadius((size.height - bleed) / 2f))
    val shape = Path().apply { addRoundRect(pill) }
    onDrawWithContent {
        drawContent()
        clipPath(shape) { drawRect(ink, Offset(0f, bleed), Size(size.width * filled().coerceIn(0f, 1f), size.height)) }
    }
}

/** `.credits`: the film's progress in a thin bar, and "Credits": the up-next card's company at the foot. */
@Composable
internal fun CreditsLine(live: PlayerLive, modifier: Modifier = Modifier) {
    val progress = live.progress.collectAsStateWithLifecycle()
    val colors = VelvetTheme.colors
    Row(
        modifier.padding(start = EdgeStart, bottom = CreditsFoot),
        horizontalArrangement = Arrangement.spacedBy(CreditsGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(
            Modifier.size(CreditsBar, CreditsBarHeight).drawWithCache {
                val corner = CornerRadius(size.height / 2f)
                onDrawBehind {
                    val now = progress.value
                    val duration = now.durationMs?.takeIf { it > 0 }
                    val played = duration?.let { now.positionMs.toFloat() / it }?.coerceIn(0f, 1f) ?: 0f
                    drawRoundRect(colors.trackOnPicture, cornerRadius = corner)
                    drawRoundRect(colors.accent, size = Size(size.width * played, size.height), cornerRadius = corner)
                }
            }
        )
        PictureText(stringResource(R.string.player_credits), VelvetTheme.type.caption)
    }
}
