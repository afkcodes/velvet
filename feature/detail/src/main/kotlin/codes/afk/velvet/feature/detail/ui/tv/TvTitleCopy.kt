package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ProgressBar
import codes.afk.velvet.core.designsystem.hanji.TvCircleButton
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.LogoImage
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.sources.SourceBadges
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.PlayStatus
import codes.afk.velvet.feature.detail.PlayUi
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.TitleAction
import codes.afk.velvet.feature.detail.TitleUi
import codes.afk.velvet.feature.detail.ui.TitleFacts

// The TV series mock's `.ts-words`: 48 in, 36 down, 640 wide; the logo 10 under the eyebrow in a 52 dp box, at most 280
// wide, at its bottom left; the facts 12 under it with the tags 14 after them; the story 10 under, two lines in 440;
// the buttons 14 under, 12 apart; what Play plays 12 under them, a 120 dp bar 10 before its words.
private val WordsTop = 36.dp
private val WordsWidth = 640.dp
private val LogoTop = 10.dp
private val LogoWidth = 280.dp
private val LogoHeight = 52.dp
private val FactsTop = 12.dp
private val TagsGap = 14.dp
private val StoryTop = 10.dp
private val StoryWidth = 440.dp
private const val STORY_LINES = 2
private val ActionsTop = 14.dp
private val ActionGap = 12.dp
private val UnderTop = 12.dp
private val UnderGap = 10.dp
private val UnderBar = 120.dp

/** The words over the picture that are quieter (`.on-art .soft`): the words' ink at 80 %. */
private const val SOFT = .8f

/** The requesters of the page's buttons: Play takes focus first, Sources and "⋯" get it back from their panels. */
internal class TvTitleFocus {
    val play: FocusRequester = FocusRequester()
    val sources: FocusRequester = FocusRequester()
    val more: FocusRequester = FocusRequester()

    /** The episodes' row, which remembers the episode that was focused: where a long press's panel hands focus back. */
    val episodes: FocusRequester = FocusRequester()
}

/**
 * The words of a title on TV over its picture (the TV series mock): the eyebrow, the logo, the rating and facts with
 * the quality tags, two lines of the story, then Sources (before Play), Play or Resume with the episode it plays, My
 * List and "⋯", each a control over the picture that carries its own dark; and what Play plays under them.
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
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    val soft = colors.onScrim.copy(alpha = SOFT)
    Column(modifier.padding(top = WordsTop).width(WordsWidth).testTag("detail:words")) {
        BasicText(page.title.kicker.uppercase(), style = type.eyebrow, color = { soft }, maxLines = 1)
        TvLogo(page.title, Modifier.padding(top = LogoTop))
        Row(Modifier.padding(top = FactsTop), verticalAlignment = Alignment.CenterVertically) {
            TitleFacts(page.title, ink = soft, star = colors.onScrim)
            if (page.badges.isNotEmpty()) {
                Spacer(Modifier.width(TagsGap))
                SourceBadges(page.badges, ink = colors.onScrim)
            }
        }
        page.about.overview?.let {
            BasicText(
                it,
                Modifier.padding(top = StoryTop).widthIn(max = StoryWidth),
                style = type.story,
                color = { soft },
                maxLines = STORY_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TvActions(page, actions, focus, onSources, onMore, Modifier.padding(top = ActionsTop))
        page.play?.let { TvUnderPlay(it, soft, Modifier.padding(top = UnderTop)) }
    }
}

/** `.ts-acts`: Sources, Play, My List and "⋯", 12 apart. */
@Composable
private fun TvActions(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    focus: TvTitleFocus,
    onSources: () -> Unit,
    onMore: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(ActionGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvCircleButton(
            VelvetGlyph.Layers,
            stringResource(UiR.string.sources_title),
            onSources,
            Modifier.focusRequester(focus.sources).testTag("btn:sources"),
        )
        TvPlayButton(page.play, actions, Modifier.focusRequester(focus.play).testTag("btn:play"))
        TvCircleButton(
            if (page.onMyList) VelvetGlyph.Check else VelvetGlyph.Plus,
            stringResource(if (page.onMyList) R.string.detail_remove_from_list else R.string.detail_add_to_list),
            { actions.onAction(TitleAction.ToggleMyList) },
            Modifier.testTag("btn:list"),
            active = page.onMyList,
        )
        onMore?.let {
            TvCircleButton(
                VelvetGlyph.More,
                stringResource(R.string.detail_more_actions),
                it,
                Modifier.focusRequester(focus.more).testTag("btn:more"),
            )
        }
    }
}

/** The title's logo in its 52 dp box, or its name where it has none or it cannot be loaded. */
@Composable
private fun TvLogo(title: TitleUi, modifier: Modifier = Modifier) {
    val colors = VelvetTheme.colors
    Box(modifier.height(LogoHeight), contentAlignment = Alignment.BottomStart) {
        LogoImage(
            title.logo,
            title.logoIsDark == true,
            title.name,
            LogoWidth,
            LogoHeight,
            name = {
                BasicText(
                    title.name,
                    style = VelvetTheme.type.display,
                    color = { colors.onScrim },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
        )
    }
}

/**
 * Play as its status says, Hanji's button over the picture: looking (the spinner in the glyph's place, then "Still
 * looking…"), nothing to play (asks again), or ready, with the episode it plays as its value ("S1 · E4").
 */
@Composable
private fun TvPlayButton(play: PlayUi?, actions: DetailActions, modifier: Modifier = Modifier) {
    val status = play?.status
    when {
        play == null || status == PlayStatus.NothingToPlay ->
            TvPillButton(stringResource(R.string.detail_nothing_to_play), actions::onRetry, modifier, ButtonKind.Over)
        status is PlayStatus.Finding ->
            TvPillButton(
                if (status.slow) stringResource(R.string.detail_still_looking) else play.label,
                onClick = {},
                modifier = modifier,
                kind = ButtonKind.Over,
                icon = VelvetGlyph.Play,
                busy = true,
            )
        else ->
            TvPillButton(
                play.label,
                actions::onPlay,
                modifier,
                kind = ButtonKind.Over,
                icon = VelvetGlyph.Play,
                value = play.episode,
            )
    }
}

/**
 * `.ts-resume`: how far in, on the accent's bar over the picture, and what Play plays ("Twice Born · 38 min left");
 * with nothing to play, that no add-on has it (OK on the button asks again).
 */
@Composable
private fun TvUnderPlay(play: PlayUi, soft: Color, modifier: Modifier = Modifier) {
    val type = VelvetTheme.type.sub
    if (play.status == PlayStatus.NothingToPlay) {
        BasicText(
            "${stringResource(UiR.string.sources_nobody_has_it)} · ${stringResource(UiR.string.sources_try_again)}",
            modifier,
            style = type,
            color = { soft },
        )
        return
    }
    val line = play.line ?: return
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(UnderGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        play.progress?.let { progress -> ProgressBar({ progress }, Modifier.width(UnderBar), onPicture = true) }
        BasicText(line, style = type, color = { soft }, maxLines = 1)
    }
}
