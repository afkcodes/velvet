package codes.afk.velvet.feature.detail.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.frost.Backdrop
import codes.afk.velvet.core.designsystem.frost.StatusBarStrip
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.frost.rememberStripShown
import codes.afk.velvet.core.designsystem.motion.arrival
import codes.afk.velvet.core.designsystem.motion.rememberArrivedAfter
import codes.afk.velvet.core.designsystem.phone.PhoneButton
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.HeroLookBaking
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.Starting
import kotlin.coroutines.CoroutineContext

private const val HERO = "hero"

/** With Back and "⋯" floating over the page, the status bar's strip reaches under them too (`.sbar.tall`). */
private val StripUnderButtons = 70.dp

/**
 * A title's page on the phone, the mocks' `title-movie.html` and `title-series.html`: the art full bleed from the top
 * with the words at its foot, the story and the people, the episodes of a series, and more of the genre, in one list
 * that scrolls under the tab bar; Back and "⋯" float over it. Until the title has loaded the hero shows [cover], the
 * card that opened it, whose picture flies into the hero ([flight], the title's). [openSources] raises the sources at
 * once (the player's "Choose another"); [seeAll] shows More's "See all". The hero's look is baked where [heroBaking]
 * says.
 */
@Composable
internal fun DetailPhoneScreen(
    state: DetailUiState,
    actions: DetailActions,
    modifier: Modifier = Modifier,
    cover: String? = null,
    flight: FlightKey? = null,
    openSources: Boolean = false,
    seeAll: Boolean = false,
    heroBaking: () -> CoroutineContext = { HeroLookBaking },
) {
    val loaded = state as? DetailUiState.Loaded
    val arrived = rememberArrivedAfter(state is DetailUiState.Loading)
    val list = rememberLazyListState()
    // The page, which the status bar's strip and the top row frost; and the stage, which the hero's glass frosts.
    val page = rememberBackdrop()
    val stage = rememberBackdrop()
    val words = remember { WordsTop() }
    val showMenu = loaded?.let { rememberShowMenu(it.title, it.menu, actions) }
    Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:detail")) {
        if (state == DetailUiState.Failed) {
            FailedMessage(actions)
        } else {
            Box(Modifier.fillMaxSize().backdropSource(page)) {
                TitleStage(
                    loaded?.title?.art,
                    cover,
                    words,
                    Modifier.followHero(list, HERO).backdropSource(stage),
                    flight = flight,
                    baking = heroBaking(),
                )
                TitleList(loaded, actions, list, stage, words, openSources, seeAll, Modifier.arrival(arrived))
            }
            StatusBarStrip(page, shown = rememberStripShown(list), below = StripUnderButtons)
        }
        TitleTopBar(page, actions::onBack, showMenu)
    }
}

@Composable
private fun TitleList(
    page: DetailUiState.Loaded?,
    actions: DetailActions,
    list: LazyListState,
    stage: Backdrop,
    words: WordsTop,
    openSources: Boolean,
    seeAll: Boolean,
    modifier: Modifier = Modifier,
) {
    val showSources = page?.let { rememberShowSources(it.sources, actions) }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSources != null) {
        if (openSources && !opened && showSources != null) {
            opened = true
            showSources()
        }
    }
    // An episode's sources are raised once the page says they are that episode's, so the sheet never shows another's.
    var asked by remember { mutableStateOf<String?>(null) }
    val raise = rememberUpdatedState(showSources)
    LaunchedEffect(asked, page?.sources?.videoId) {
        val episode = asked ?: return@LaunchedEffect
        if (episode == page?.sources?.videoId) {
            asked = null
            raise.value?.invoke()
        }
    }
    val episodeSources: (String) -> Unit =
        remember(actions) {
            { videoId ->
                actions.onSourcesOf(videoId)
                asked = videoId
            }
        }
    LazyColumn(
        modifier.fillMaxSize().testTag("detail:list"),
        list,
        PaddingValues(bottom = tabBarClearance()),
    ) {
        item(key = HERO, contentType = HERO) {
            if (page == null || showSources == null) {
                Spacer(Modifier.fillMaxWidth().height(HeroHeight - StoryPull))
            } else {
                TitleHero(page, actions, stage, words, showSources)
            }
        }
        if (page != null) titleSections(page, actions, stage, seeAll, episodeSources)
    }
}

private fun LazyListScope.titleSections(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    stage: Backdrop,
    seeAll: Boolean,
    onEpisodeSources: (String) -> Unit,
) {
    item(key = "about", contentType = "about") { About(page.about) }
    page.cast?.let { cast -> item(key = "cast", contentType = "cast") { CastRail(cast, actions) } }
    page.episodes?.let { episodes(it, page.starting, actions, stage, onEpisodeSources) }
    page.more?.let { more ->
        item(key = "more", contentType = "more") { MoreRail(more, actions, seeAll) }
    }
}

private fun LazyListScope.episodes(
    episodes: EpisodesUi,
    starting: Starting?,
    actions: DetailActions,
    stage: Backdrop,
    onSources: (String) -> Unit,
) {
    item(key = "episodes", contentType = "episodes") { EpisodesHeading(episodes, actions, stage) }
    item(key = "episodes:gap", contentType = "gap") { EpisodesTopGap() }
    itemsIndexed(
        episodes.episodes,
        key = { _, episode -> "episode:${episode.videoId}" },
        contentType = { _, _ -> "episode" },
    ) { index, episode ->
        val nothing = (starting as? Starting.NothingToPlay)?.videoId == episode.videoId
        EpisodeRow(
            episode,
            notice = if (nothing) stringResource(UiR.string.sources_nobody_has_it) else null,
            stage = stage,
            onPlay = { actions.onPlayEpisode(episode.videoId) },
            onSources = { onSources(episode.videoId) },
            modifier = Modifier.padding(top = if (index > 0) EpisodeGap else 0.dp),
        )
    }
}

/** The title did not load: say so, and offer to ask again. */
@Composable
private fun FailedMessage(actions: DetailActions) {
    val type = VelvetTheme.typography
    Box(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = VelvetSpacing.xl),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md)) {
            BasicText(stringResource(R.string.detail_failed_title), style = type.pageTitle)
            BasicText(stringResource(R.string.detail_failed_body), style = type.body)
            PhoneButton(
                stringResource(UiR.string.sources_try_again),
                actions::onRetry,
                Modifier.fillMaxWidth().testTag("btn:retry"),
                style = ButtonStyle.Primary,
            )
        }
    }
}
