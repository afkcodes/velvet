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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.flight.FlightBed
import codes.afk.velvet.core.designsystem.flight.FlightBedLayer
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.ui.HeroLookBaking
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.tabBarClearance
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.Starting
import codes.afk.velvet.feature.detail.TitleAction
import codes.afk.velvet.feature.detail.ui.Story
import kotlin.coroutines.CoroutineContext

private const val HERO = "hero"

// `.pt-story`: 20 under the release line, four lines.
private val StoryTop = 20.dp
private const val STORY_LINES = 4
private val MessageSide = 24.dp
private val MessageGap = 12.dp

/**
 * A title's page on the phone, the phone title mock (`phone-title`): the picture full bleed from the top with the words
 * at its foot, then Play and My List, what Play plays and how far in, the release Play picks (which raises the
 * sources), the story and the facts, the cast, the episodes of a series, and more like it, in one list that scrolls
 * under the tab bar; Back and "⋯" float over it. Until the title has loaded the hero shows [cover], the card that
 * opened it, whose picture flies into the hero ([flight], the title's). [openSources] raises the sources at once (the
 * player's "Choose another"); [seeAll] shows More's "See all". The hero's look is baked where [heroBaking] says.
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
    val list = rememberLazyListState()
    val showMenu = loaded?.let { rememberShowMenu(it.title, it.menu, actions) }
    Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:detail")) {
        if (state == DetailUiState.Failed) {
            FailedMessage(actions)
        } else {
            // The hero's bed, where a card's picture flies in and leaves from, stands behind the list and not in it: a
            // list cuts what it holds at its edges, and the flyer spends most of its way over the page under this one.
            val bed = remember { FlightBed() }
            FlightBedLayer(bed)
            TitleList(loaded, actions, list, TitleOpening(cover, flight, bed, openSources, seeAll), heroBaking())
            StatusBarGround(list)
        }
        TitleTopBar(actions::onBack, showMenu)
    }
}

/**
 * How the page was opened: the card's [cover] and [flight] (drawn in [bed] on its way), the sources at once, and
 * whether "See all" can go.
 */
@Immutable
private data class TitleOpening(
    val cover: String?,
    val flight: FlightKey?,
    val bed: FlightBed,
    val openSources: Boolean,
    val seeAll: Boolean,
)

@Composable
private fun TitleList(
    page: DetailUiState.Loaded?,
    actions: DetailActions,
    list: LazyListState,
    opening: TitleOpening,
    baking: CoroutineContext,
) {
    val showSources = page?.let { rememberShowSources(it.sources, actions) }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSources != null) {
        if (opening.openSources && !opened && showSources != null) {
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
    LazyColumn(Modifier.fillMaxSize().testTag("detail:list"), list, PaddingValues(bottom = tabBarClearance())) {
        item(key = HERO, contentType = HERO) { TitleHero(page, opening.cover, opening.flight, opening.bed, baking) }
        if (page != null && showSources != null) {
            titleSections(page, actions, showSources, opening.seeAll, episodeSources)
        }
    }
}

private fun LazyListScope.titleSections(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    showSources: () -> Unit,
    seeAll: Boolean,
    onEpisodeSources: (String) -> Unit,
) {
    item(key = "actions", contentType = "actions") { TitleActions(page, actions) }
    page.play?.let { play ->
        item(key = "under", contentType = "under") {
            UnderPlay(play, startOver = page.menu.any { it is TitleAction.StartOver }, actions = actions)
        }
    }
    item(key = "picks", contentType = "picks") { PlayPicks(page.sources, showSources) }
    page.about.overview?.let { story ->
        item(key = "story", contentType = "story") {
            Story(story, STORY_LINES, Modifier.padding(start = PageSide, end = PageSide, top = StoryTop))
        }
    }
    item(key = "facts", contentType = "facts") { Facts(page.about.facts) }
    page.cast?.let { cast -> item(key = "cast", contentType = "cast") { CastRail(cast, actions) } }
    page.episodes?.let { episodes(it, page.starting, actions, onEpisodeSources) }
    page.more?.let { more ->
        item(key = "more", contentType = "more") {
            MoreRail(more, actions::onOpenTitle, onSeeAll = { actions.onSeeAll(more.seeAll) }.takeIf { seeAll })
        }
    }
}

private fun LazyListScope.episodes(
    episodes: EpisodesUi,
    starting: Starting?,
    actions: DetailActions,
    onSources: (String) -> Unit,
) {
    item(key = "episodes", contentType = "episodes") { EpisodesHeading(episodes, actions) }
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
            onPlay = { actions.onPlayEpisode(episode.videoId) },
            onSources = { onSources(episode.videoId) },
            modifier = Modifier.padding(top = if (index > 0) EpisodeGap else 0.dp),
        )
    }
}

/**
 * The paper under the status bar once the hero has gone under it, so the clock never stands on the page's words; over
 * the hero, nothing. Read while drawing: scrolling recomposes nothing.
 */
@Composable
private fun StatusBarGround(list: LazyListState) {
    val ground = VelvetTheme.colors.bg
    Spacer(
        Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).drawBehind {
            val hero = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == HERO }
            val heroFoot = hero?.let { it.offset + it.size } ?: Int.MIN_VALUE
            if (heroFoot < size.height) drawRect(ground)
        }
    )
}

/** The title did not load: say so, and offer to ask again. */
@Composable
private fun FailedMessage(actions: DetailActions) {
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Box(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = MessageSide),
        contentAlignment = Alignment.CenterStart,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MessageGap)) {
            BasicText(stringResource(R.string.detail_failed_title), style = type.title, color = { colors.fg })
            BasicText(stringResource(R.string.detail_failed_body), style = type.story, color = { colors.fgDim })
            PillButton(
                stringResource(UiR.string.sources_try_again),
                actions::onRetry,
                Modifier.fillMaxWidth().testTag("btn:retry"),
                kind = ButtonKind.Primary,
                size = ButtonSize.Large,
            )
        }
    }
}
