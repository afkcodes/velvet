package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.player.FailureKind
import codes.afk.velvet.feature.player.FailureUi
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.R
import codes.afk.velvet.feature.player.ResumePrompt
import codes.afk.velvet.feature.player.SoundNoticeUi
import codes.afk.velvet.feature.player.StartingUi
import codes.afk.velvet.feature.player.StatRow
import codes.afk.velvet.feature.player.StillWatchingUi
import java.util.Locale
import kotlinx.collections.immutable.ImmutableList

// `.stats`: 70 from the top, 44 from the left, 330 wide, radius 18, padding 12 / 16 / 14; names 92 wide, 10 before
// their values, rows 4 apart, 6 under the label.
private val StatsTop = 70.dp
private val StatsWidth = 330.dp
private val StatsRadius = 18.dp
private val StatsPadTop = 12.dp
private val StatsPadSide = 16.dp
private val StatsPadFoot = 14.dp
private val StatNameWidth = 92.dp
private val StatGap = 10.dp
private val StatRowGap = 4.dp
private val StatsLabelBelow = 6.dp

/** What a moment shows, kept whole so that it fades out as it was even after the state has moved on. */
@Immutable
internal sealed interface MomentContent {
    data class Starting(val starting: StartingUi, val title: String, val percent: Int) : MomentContent

    data class Resume(val prompt: ResumePrompt) : MomentContent

    data class Failed(val kind: FailureKind, val failure: FailureUi?) : MomentContent

    data class Still(val still: StillWatchingUi) : MomentContent

    data class NoSound(val notice: SoundNoticeUi) : MomentContent
}

internal fun momentContentOf(state: PlayerUiState, moment: Moment?): MomentContent? =
    when (moment) {
        Moment.Starting ->
            state.starting?.let {
                MomentContent.Starting(it, state.title, (state.playback as? PlaybackUi.Starting)?.percent ?: 0)
            }
        Moment.Resume -> state.resume?.let(MomentContent::Resume)
        Moment.Failed -> (state.playback as? PlaybackUi.Failed)?.let { MomentContent.Failed(it.kind, state.failure) }
        Moment.StillWatching -> state.stillWatching?.let(MomentContent::Still)
        Moment.NoSound -> state.soundNotice?.let(MomentContent::NoSound)
        null -> null
    }

/**
 * The moments over the picture, each fading in and out on Uta's `Fade`: the one that holds the middle (starting,
 * resume, a failure, "still watching?") with Back beside it; the up-next card and the credits; the buffer's own glass;
 * Skip intro or recap; the stats.
 */
@Composable
internal fun BoxScope.Moments(
    state: PlayerUiState,
    look: PhoneLook,
    live: PlayerLive,
    actions: PlayerActions,
    picture: Backdrop?,
) {
    Appearing(momentContentOf(state, look.moment), Feels.Fade) { moment, shown ->
        Box(Modifier.matchParentSize().graphicsLayer { alpha = shown() }) {
            MiddleMoment(moment, actions, picture, Modifier.align(Alignment.Center))
            if (moment !is MomentContent.Still) BackButton(actions, picture, Modifier.backPlace())
        }
    }
    Appearing(state.upNext.takeIf { look.upNext }, Feels.Fade) { card, shown ->
        Box(Modifier.matchParentSize().graphicsLayer { alpha = shown() }) {
            CreditsLine(live, Modifier.align(Alignment.BottomStart))
            UpNextCard(
                card,
                counting = state.isPlaying,
                actions,
                picture,
                Modifier.align(Alignment.BottomEnd).padding(end = EdgeEnd, bottom = UpNextFoot),
            )
        }
    }
    Appearing(look.buffering, Feels.Fade) { percent, shown ->
        Box(
            Modifier.align(Alignment.Center)
                .graphicsLayer { alpha = shown() }
                .frostGlass(picture)
                .testTag("player:buffering")
        ) {
            BufferRing(percent)
        }
    }
    // Skip intro or recap while the playhead is in it, and the controls are away: they have their own way through.
    Appearing(state.skip.takeIf { look.moment == null && !look.controls && !state.lock.locked }, Feels.Fade) {
        skip,
        shown ->
        SkipPill(
            skip,
            actions,
            picture,
            Modifier.align(Alignment.BottomEnd).padding(end = EdgeEnd, bottom = CreditsFoot).graphicsLayer {
                alpha = shown()
            },
        )
    }
    // The stats stand where the transport does: they step aside while the controls are up, as the mock shows them.
    Appearing(state.stats.takeIf { !look.controls }, Feels.Fade) { rows, shown ->
        StatsCard(rows, picture, Modifier.graphicsLayer { alpha = shown() })
    }
}

@Composable
private fun MiddleMoment(
    moment: MomentContent,
    actions: PlayerActions,
    picture: Backdrop?,
    modifier: Modifier = Modifier,
) {
    when (moment) {
        is MomentContent.Starting -> StartWords(moment.starting, moment.title, moment.percent, modifier)
        is MomentContent.Resume -> ResumeCard(moment.prompt, actions, picture, modifier)
        is MomentContent.Failed -> FailureCard(moment.kind, moment.failure, actions, picture, modifier)
        is MomentContent.Still -> StillWatchingCard(moment.still, actions, picture, modifier)
        is MomentContent.NoSound -> SoundNoticeCard(moment.notice, actions, picture, modifier)
    }
}

/** Stats for nerds (`.stats`): a quiet card of glass, each line's name and its value in DM Mono. */
@Composable
private fun StatsCard(rows: ImmutableList<StatRow>, picture: Backdrop?, modifier: Modifier = Modifier) {
    val typography = VelvetTheme.typography.player
    Column(
        modifier
            .padding(start = EdgeStart, top = StatsTop)
            .width(StatsWidth)
            .frostGlass(picture, radius = StatsRadius)
            .padding(start = StatsPadSide, end = StatsPadSide, top = StatsPadTop, bottom = StatsPadFoot)
            .testTag("player:stats")
    ) {
        BasicText(stringResource(R.string.player_stats).uppercase(Locale.ROOT), style = typography.label)
        Spacer(Modifier.height(StatsLabelBelow))
        Column(verticalArrangement = Arrangement.spacedBy(StatRowGap)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(StatGap)) {
                    BasicText(row.label, Modifier.width(StatNameWidth), style = typography.statName)
                    BasicText(row.value, style = typography.statValue)
                }
            }
        }
    }
}
