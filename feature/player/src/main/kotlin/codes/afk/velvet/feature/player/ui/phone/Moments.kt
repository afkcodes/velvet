package codes.afk.velvet.feature.player.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.motion.Feels
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.feature.player.PlayerActions
import codes.afk.velvet.feature.player.PlayerLive
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ui.fading

/** The moments stand as far in from the screen's sides as the controls do (`.pp`: 40). */
internal val EdgeStart = 40.dp
internal val EdgeEnd = 40.dp

/** The buffer's own disc while the controls are away. */
private val BufferSize = 72.dp

/**
 * The moments over the picture, each fading in and out on Uta's `Fade` (drawn at an alpha, with no offscreen buffer):
 * the one that holds the middle (starting, resume, a failure, "still watching?") with Back beside it; the up-next card
 * and the credits; the buffer's own disc; Skip intro or recap; the step down's notice or offer; the stats. Each carries
 * its own dark over the film, and counts as drawn over it ([over]).
 */
@Composable
internal fun BoxScope.Moments(
    state: PlayerUiState,
    look: PhoneLook,
    live: PlayerLive,
    actions: PlayerActions,
    over: OverFilm,
) {
    val upright = isUpright()
    Appearing(momentContentOf(state, look.moment), Feels.Fade, over) { moment, shown ->
        Box(Modifier.matchParentSize().fading(shown)) {
            MiddleMoment(moment, actions, Modifier.align(Alignment.Center))
            if (moment !is MomentContent.Still) BackButton(actions, Modifier.backPlace(upright))
        }
    }
    Appearing(state.upNext.takeIf { look.upNext }, Feels.Fade, over) { card, shown ->
        Box(Modifier.matchParentSize().fading(shown)) {
            CreditsLine(live, Modifier.align(Alignment.BottomStart))
            UpNextCard(
                card,
                counting = state.isPlaying,
                actions,
                Modifier.align(Alignment.BottomEnd).padding(end = EdgeEnd, bottom = UpNextFoot),
            )
        }
    }
    Appearing(look.waiting, Feels.Fade, over) { waiting, shown ->
        BufferDisc(waiting, BufferSize, Modifier.align(Alignment.Center).fading(shown).testTag("player:buffering"))
    }
    // Skip intro or recap while the playhead is in it, and the controls are away: they have their own way through.
    Appearing(state.skip.takeIf { look.moment == null && !look.controls && !state.lock.locked }, Feels.Fade, over) {
        skip,
        shown ->
        SkipPill(
            skip,
            actions,
            Modifier.align(Alignment.BottomEnd).padding(end = EdgeEnd, bottom = CreditsFoot).fading(shown),
        )
    }
    // The step down's notice or offer, in Skip's pill on its foot line, in the middle: like Skip, only while the
    // controls are away, and never over the up-next card. The note about a placeholder stands in its place.
    val noteRoom = look.moment == null && !look.controls && !look.upNext && !state.lock.locked
    Appearing(state.placeholderNote.takeIf { noteRoom && state.stepDown == null }, Feels.Fade, over) { note, shown ->
        PlaceholderPill(
            note,
            // Its words are long: held upright they take two lines, clear of the screen's edges.
            Modifier.align(Alignment.BottomCenter)
                .padding(start = VelvetSpacing.s4, end = VelvetSpacing.s4, bottom = CreditsFoot)
                .fading(shown),
        )
    }
    Appearing(state.stepDown.takeIf { noteRoom }, Feels.Fade, over) { stepDown, shown ->
        StepDownPill(
            stepDown,
            actions,
            Modifier.align(Alignment.BottomCenter).padding(bottom = CreditsFoot).fading(shown),
        )
    }
    // The stats stand where the transport does: they step aside while the controls are up, as the mock shows them,
    // and come back where they were scrolled to.
    val statsScroll = rememberScrollState()
    Appearing(state.stats.takeIf { !look.controls }, Feels.Fade, over) { sections, shown ->
        StatsCard(sections, statsScroll, actions, Modifier.fading(shown))
    }
}

@Composable
private fun MiddleMoment(moment: MomentContent, actions: PlayerActions, modifier: Modifier = Modifier) {
    when (moment) {
        is MomentContent.Starting -> StartWords(moment.starting, moment.title, moment.percent, modifier)
        is MomentContent.Resume -> ResumeCard(moment.prompt, actions, modifier)
        is MomentContent.Failed -> FailureCard(moment.kind, moment.failure, actions, modifier)
        is MomentContent.Still -> StillWatchingCard(moment.still, actions, modifier)
        is MomentContent.NoSound -> SoundNoticeCard(moment.notice, actions, modifier)
    }
}
