package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.icon.RemixIcon
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvCircleIconButton
import codes.afk.velvet.core.ui.LogoImage
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.PlayStatus
import codes.afk.velvet.feature.detail.PlayUi
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.TitleAction
import codes.afk.velvet.feature.detail.TitleUi
import codes.afk.velvet.feature.detail.ui.SourceBadges

// The TV Title mock's `.tcopy`: 48 in, 52 down, 400 wide; the logo at most 300 by 90, anchored at its bottom left.
private val CopyTop = 52.dp
private val CopyWidth = 400.dp
private val LogoWidth = 300.dp
private val LogoHeight = 90.dp
private val Gap = 12.dp
private val BadgesTop = 10.dp
private val ActionsTop = 18.dp
private val ActionGap = 16.dp
private val LineGap = 6.dp
private val Star = 14.dp
private const val OVERVIEW_LINES = 2
private val ResumeGap = 10.dp
private val ResumeBar = 70.dp
private val ResumeBarHeight = 3.dp

/** The requesters of the hero's buttons: Play takes focus first, Sources and "⋯" get it back from their panels. */
internal class TvTitleFocus {
    val play: FocusRequester = FocusRequester()
    val sources: FocusRequester = FocusRequester()
    val more: FocusRequester = FocusRequester()

    /** The episodes' row, which remembers the episode that was focused: where a long press's panel hands focus back. */
    val episodes: FocusRequester = FocusRequester()

    /** The person in the cast whose page was opened: where Back from it hands focus back. */
    val cast: FocusRequester = FocusRequester()
}

/**
 * The words of a title on TV, at the left over the shade: the kicker, the logo, the rating and facts, the badges, two
 * lines of the story, then Sources, Play, My List and "⋯", and what Play plays under them.
 */
@Composable
internal fun TvTitleCopy(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    focus: TvTitleFocus,
    onSources: () -> Unit,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val type = VelvetTheme.typography
    Column(modifier.padding(top = CopyTop).width(CopyWidth).testTag("detail:words")) {
        BasicText(page.title.kicker.uppercase(), style = type.eyebrow)
        TvLogo(page.title, Modifier.padding(top = Gap))
        TvByLine(page.title, Modifier.padding(top = Gap))
        if (page.badges.isNotEmpty()) SourceBadges(page.badges, Modifier.padding(top = BadgesTop))
        page.about.overview?.let {
            BasicText(
                it,
                Modifier.padding(top = Gap),
                style = type.overview,
                maxLines = OVERVIEW_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier.padding(top = ActionsTop),
            horizontalArrangement = Arrangement.spacedBy(ActionGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvCircleIconButton(
                RemixIcon.Layers,
                stringResource(R.string.detail_sources),
                onSources,
                Modifier.focusRequester(focus.sources).testTag("btn:sources"),
            )
            TvPlayButton(page.play, actions, Modifier.focusRequester(focus.play).testTag("btn:play"))
            TvCircleIconButton(
                if (page.onMyList) RemixIcon.Check else RemixIcon.Plus,
                stringResource(if (page.onMyList) R.string.detail_remove_from_list else R.string.detail_add_to_list),
                { actions.onAction(TitleAction.ToggleMyList) },
                Modifier.testTag("btn:list"),
            )
            onMore?.let {
                TvCircleIconButton(
                    RemixIcon.More,
                    stringResource(R.string.detail_more_actions),
                    it,
                    Modifier.focusRequester(focus.more).testTag("btn:more"),
                )
            }
        }
        page.play?.let { TvUnderPlay(it, Modifier.padding(top = Gap)) }
    }
}

/** The title's logo, or its name where it has none or it cannot be loaded. */
@Composable
private fun TvLogo(title: TitleUi, modifier: Modifier = Modifier) {
    LogoImage(
        title.logo,
        title.logoIsDark == true,
        title.name,
        LogoWidth,
        LogoHeight,
        name = { BasicText(title.name, style = VelvetTheme.typography.pageTitle, maxLines = 2) },
        modifier = modifier,
    )
}

@Composable
private fun TvByLine(title: TitleUi, modifier: Modifier = Modifier) {
    val meta = VelvetTheme.typography.heroMeta
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(LineGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        title.rating?.let { rating ->
            VelvetIcon(RemixIcon.Star, null, Modifier.size(Star), tint = VelvetColors.fg)
            BasicText(rating, style = meta.copy(color = VelvetColors.fg, fontWeight = FontWeight.SemiBold))
        }
        val facts = title.facts.joinToString(" · ")
        if (facts.isNotEmpty()) BasicText(if (title.rating != null) "· $facts" else facts, style = meta, maxLines = 1)
    }
}

/** Play as its status says: looking (the spinner, then "Still looking…"), nothing to play (asks again), or ready. */
@Composable
private fun TvPlayButton(play: PlayUi?, actions: DetailActions, modifier: Modifier = Modifier) {
    val status = play?.status
    when {
        play == null || status == PlayStatus.NothingToPlay ->
            TvButton(stringResource(R.string.detail_nothing_to_play), actions::onRetry, modifier)
        status is PlayStatus.Finding ->
            TvButton(
                if (status.slow) stringResource(R.string.detail_still_looking) else play.label,
                onClick = {},
                modifier = modifier,
                style = ButtonStyle.Primary,
                busy = true,
            )
        else -> TvButton(play.label, actions::onPlay, modifier, style = ButtonStyle.Primary, icon = RemixIcon.Play)
    }
}

/** How far in and what Play plays; with nothing to play, that no add-on has it (OK on the button asks again). */
@Composable
private fun TvUnderPlay(play: PlayUi, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography.resumeLine
    if (play.status == PlayStatus.NothingToPlay) {
        BasicText(
            "${stringResource(R.string.detail_nobody_has_it)} · ${stringResource(R.string.detail_try_again)}",
            modifier,
            style = type,
        )
        return
    }
    val line = play.line ?: return
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ResumeGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        play.progress?.let { progress ->
            Box(Modifier.size(ResumeBar, ResumeBarHeight).clip(VelvetShapes.pill).background(VelvetColors.track)) {
                Box(Modifier.fillMaxHeight().width(ResumeBar * progress.coerceIn(0f, 1f)).background(VelvetColors.fg))
            }
        }
        BasicText(line, style = type, maxLines = 1)
    }
}
