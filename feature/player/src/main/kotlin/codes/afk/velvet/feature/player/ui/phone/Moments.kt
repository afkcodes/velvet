package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.frostGlass
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerUiState

/**
 * The moments over the picture, each fading in and out on Uta's `Fade`: the one that holds the middle (starting,
 * resume, a failure, "still watching?") with Back beside it; the up-next card and the credits; the buffer's own glass;
 * Skip intro or recap; the step down's notice or offer; the stats.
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
    // The step down's notice or offer, in Skip's pill on its foot line, in the middle: like Skip, only while the
    // controls are away, and never over the up-next card. The note about a placeholder stands in its place.
    val noteRoom = look.moment == null && !look.controls && !look.upNext && !state.lock.locked
    Appearing(state.placeholderNote.takeIf { noteRoom && state.stepDown == null }, Feels.Fade) { note, shown ->
        PlaceholderPill(
            note,
            picture,
            // Its words are long: held upright they take two lines, clear of the screen's edges.
            Modifier.align(Alignment.BottomCenter)
                .padding(start = VelvetSpacing.lg, end = VelvetSpacing.lg, bottom = CreditsFoot)
                .graphicsLayer { alpha = shown() },
        )
    }
    Appearing(state.stepDown.takeIf { noteRoom }, Feels.Fade) { stepDown, shown ->
        StepDownPill(
            stepDown,
            actions,
            picture,
            Modifier.align(Alignment.BottomCenter).padding(bottom = CreditsFoot).graphicsLayer { alpha = shown() },
        )
    }
    // The stats stand where the transport does: they step aside while the controls are up, as the mock shows them,
    // and come back where they were scrolled to.
    val statsScroll = rememberScrollState()
    Appearing(state.stats.takeIf { !look.controls }, Feels.Fade) { sections, shown ->
        StatsCard(sections, statsScroll, picture, actions, Modifier.graphicsLayer { alpha = shown() })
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
