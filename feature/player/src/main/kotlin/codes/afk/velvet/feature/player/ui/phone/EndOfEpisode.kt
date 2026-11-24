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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.FrostPill
import codes.afk.velvet.core.designsystem.phone.LightPill
import codes.afk.velvet.core.designsystem.phone.PillSize
import codes.afk.velvet.core.designsystem.phone.PressSource
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rememberPressed
import codes.afk.velvet.core.designsystem.phone.touchTarget
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.player.COUNTDOWN_SECONDS
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.SkipKind
import codes.afk.velvet.feature.player.SkipUi
import codes.afk.velvet.feature.player.UpNextUi
import java.util.Locale

// `.upnext`: 330 wide, 32 from the right and 26 from the bottom, radius 20, padding 12, 12 between its rows.
internal val UpNextFoot = 26.dp
private val UpNextWidth = 330.dp
private val UpNextRadius = 20.dp
private val UpNextPad = 12.dp
private val StillWidth = 128.dp
private val StillHeight = 72.dp
private val StillShape = RoundedCornerShape(10.dp)
private val StillEdge = VelvetColors.fg.copy(alpha = .12f)
private val TitleAbove = 3.dp
private val MetaAbove = 2.dp
private val PillGap = 8.dp
private const val SECOND_MS = 1_000

// `.credits`: 44 from the left and 30 from the bottom; a bar 120 x 3, 8 before the word.
internal val CreditsFoot = 30.dp
private val CreditsBar = 120.dp
private val CreditsBarHeight = 3.dp
private val CreditsGap = 8.dp
private val CreditsTrack = VelvetColors.fg.copy(alpha = .26f)

// `.skip`: 44 tall, 14 in and 18 after, its glyph 20, 8 apart.
private val SkipHeight = 44.dp
private val SkipStart = 14.dp
private val SkipEnd = 18.dp
private val SkipGap = 8.dp
private val SkipGlyph = 20.dp

/**
 * Up next (the mock's `pl-upnext`): the next episode's still, number, title and length in a card of glass while the
 * credits roll on behind. Its Play counts down by filling from the left, one second at a time at an even pace while the
 * film plays ([counting]), and plays it at zero; Watch credits stays.
 */
@Composable
internal fun UpNextCard(
    card: UpNextUi,
    counting: Boolean,
    actions: PlayerActions,
    picture: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val typography = VelvetTheme.typography.player
    Column(
        modifier
            .width(UpNextWidth)
            .frostGlass(picture, radius = UpNextRadius)
            .padding(start = UpNextPad, top = UpNextPad, end = UpNextPad, bottom = UpNextPad - PillSize.Small.bleed / 2)
            .testTag("player:up-next"),
        // The pills are laid out in 48 dp, their 40 drawn in the middle: the card gives the room out of its padding.
        verticalArrangement = Arrangement.spacedBy(UpNextPad - PillSize.Small.bleed / 2),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(UpNextPad), verticalAlignment = Alignment.CenterVertically) {
            Image(
                rememberArtwork(card.thumbnail, StillWidth, StillHeight, arrives = true),
                null,
                Modifier.size(StillWidth, StillHeight)
                    .clip(StillShape)
                    .background(VelvetColors.card)
                    .border(.5.dp, StillEdge, StillShape),
                contentScale = ContentScale.Crop,
            )
            Column {
                BasicText(
                    stringResource(R.string.player_up_next, card.code).uppercase(Locale.ROOT),
                    style = typography.upNextKicker,
                )
                Spacer(Modifier.height(TitleAbove))
                BasicText(card.title, style = typography.upNextTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(MetaAbove))
                BasicText(metaOf(card), style = typography.upNextMeta, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(PillGap)) {
            val fill = rememberCountdown(card.secondsLeft, counting)
            LightPill(
                stringResource(R.string.player_play_in, card.secondsLeft),
                actions.moments::onPlayNext,
                Modifier.weight(1f).testTag("player:play-next"),
                icon = RemixIcon.Play,
                size = PillSize.Small,
                filled = { fill.value },
            )
            FrostPill(
                stringResource(R.string.player_watch_credits),
                actions.moments::onWatchCredits,
                picture,
                Modifier.weight(1f).testTag("player:watch-credits"),
                size = PillSize.Small,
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

/** `.credits`: the film's progress in a thin bar, and "Credits": the up-next card's company at the foot. */
@Composable
internal fun CreditsLine(live: PlayerLive, modifier: Modifier = Modifier) {
    val progress = live.progress.collectAsStateWithLifecycle()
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
                    drawRoundRect(CreditsTrack, cornerRadius = corner)
                    drawRoundRect(VelvetColors.fg, size = Size(size.width * played, size.height), cornerRadius = corner)
                }
            }
        )
        BasicText(stringResource(R.string.player_credits), style = VelvetTheme.typography.player.credits)
    }
}

/**
 * "Skip intro" or "Skip recap" (`.skip`): one pill of glass, its glyph the line at rest and the fill under the finger.
 */
@Composable
internal fun SkipPill(skip: SkipUi, actions: PlayerActions, picture: Backdrop?, modifier: Modifier = Modifier) {
    val source = remember { PressSource() }
    val pressed = rememberPressed(source)
    Row(
        modifier
            .pressable(actions.moments::onSkip, source = source)
            // It stands on its foot line, so its 48 dp target grows upward and nothing moves.
            .touchTarget(Alignment.BottomCenter)
            .frostGlass(picture)
            .height(SkipHeight)
            .padding(start = SkipStart, end = SkipEnd)
            .testTag("player:skip"),
        horizontalArrangement = Arrangement.spacedBy(SkipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(
            RemixIcon.NextEpisode,
            null,
            Modifier.size(SkipGlyph),
            active = pressed.value,
            tint = VelvetColors.chrome,
        )
        BasicText(
            stringResource(if (skip.kind == SkipKind.Recap) R.string.player_skip_recap else R.string.player_skip_intro),
            style = VelvetTheme.typography.player.skip,
        )
    }
}
