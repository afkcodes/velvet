package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.focus.ProvideTitleTint
import codes.afk.velvet.core.designsystem.focus.TitleTint
import codes.afk.velvet.core.designsystem.focus.rememberTitleTint
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.theme.StageTheme
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvSidePanel
import codes.afk.velvet.core.ui.BackdropBaker
import codes.afk.velvet.core.ui.R as UiR
import codes.afk.velvet.core.ui.rememberHaloArt
import codes.afk.velvet.core.ui.sources.SourcesContent
import codes.afk.velvet.core.ui.sources.TvSourcesActions
import codes.afk.velvet.core.ui.sources.TvSourcesPanel
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.ui.rememberMenuItems

/** The TV series mock's `.ts-eps`: the episodes begin 304 dp down; the words stand over the picture above them. */
private val WordsRoom = 304.dp
private val RowsTop = 24.dp
private val MessageWidth = 520.dp
private val MessageGap = 12.dp

/** Which panel is over the page. */
private enum class Panel {
    Sources,
    Menu,
}

/**
 * A title's page on TV, the TV series mock (`tv-series`): the picture at the top right, fading into the page, under the
 * words and the buttons (Sources before Play; focus starts on Play), then the episodes of a series, the cast and more
 * of the genre, in a column that scrolls as focus moves down. What has focus takes the accent's ring and the colour of
 * the title's picture. Sources and "⋯" open a panel from the right; Back closes it and focus returns to the button that
 * opened it. [openSources] opens the sources at once (the player's "Choose another"). The picture and its shades are
 * baked into one picture off the main thread, on [baker]. The title's colour is taken from its picture off the main
 * thread, unless it is known already ([tint]: a preview's, a screenshot's).
 */
@Composable
internal fun DetailTvScreen(
    state: DetailUiState,
    actions: DetailActions,
    modifier: Modifier = Modifier,
    openSources: Boolean = false,
    baker: BackdropBaker = BackdropBaker.Default,
    tint: TitleTint? = null,
) {
    Box(modifier.fillMaxSize().background(VelvetTheme.colors.bg).testTag("screen:detail")) {
        when (state) {
            is DetailUiState.Loaded -> TvTitlePage(state, actions, openSources, baker, tint)
            DetailUiState.Failed -> TvFailed(actions)
            DetailUiState.Loading -> Unit
        }
    }
}

@Composable
private fun TvTitlePage(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    openSources: Boolean,
    baker: BackdropBaker,
    known: TitleTint?,
) {
    val tint = known ?: rememberTitleTint(page.title.art, rememberHaloArt(page.title.art))
    val focus = remember { TvTitleFocus() }
    val panel = rememberSaveable { mutableStateOf(if (openSources) Panel.Sources else null) }
    val returns = remember { FocusReturn() }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        if (panel.value == null) focus.play.requestFocus()
    }
    LaunchedEffect(returns.to) {
        // Focus goes back to the button that opened a panel once the panel has let it go, a frame after it closes.
        val target = returns.to ?: return@LaunchedEffect
        withFrameNanos {}
        target.requestFocus()
        returns.to = null
    }
    val episode = rememberEpisodeAsk(page.sources.videoId) { panel.value = Panel.Sources }
    val hasMenu = rememberMenuItems(page.menu).isNotEmpty()
    ProvideTitleTint(tint) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TvTitleTop(
                page,
                actions,
                focus,
                onSources = { panel.value = Panel.Sources },
                onMore = { panel.value = Panel.Menu }.takeIf { hasMenu },
                baker = baker,
            )
            page.episodes?.let { episodes ->
                TvEpisodes(
                    episodes,
                    actions,
                    focus.episodes,
                    onSources = { videoId ->
                        actions.onSourcesOf(videoId)
                        episode.asked = videoId
                    },
                )
            }
            TvCastRow(page.cast, actions, Modifier.padding(top = RowsTop))
            page.more?.let { TvMoreRow(it, actions, Modifier.padding(top = RowsTop)) }
        }
        TvTitlePanels(page, actions, panel) { closing ->
            panel.value = null
            if (closing == Panel.Sources) actions.onSourcesOf(null)
            returns.to =
                when {
                    closing != Panel.Sources -> focus.more
                    episode.open -> focus.episodes
                    else -> focus.sources
                }
            episode.open = false
        }
    }
}

/**
 * The top of the page: the picture at the top right and the words over it, on the stage, which stays dark on every
 * paper (on Paper a band of the stage's ink, ending straight, as TV Home's does). The words have the room the mock
 * gives them over the episodes, or more if a larger font needs it.
 */
@Composable
private fun TvTitleTop(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    focus: TvTitleFocus,
    onSources: () -> Unit,
    onMore: (() -> Unit)?,
    baker: BackdropBaker,
) {
    val onPaper = !VelvetTheme.colors.isDark
    StageTheme {
        val ground = VelvetTheme.colors.bg
        Box(
            Modifier.fillMaxWidth()
                .heightIn(min = WordsRoom)
                .then(if (onPaper) Modifier.background(ground) else Modifier)
        ) {
            TvTitleArt(page.title.art, onPaper, baker, Modifier.align(Alignment.TopEnd))
            TvTitleCopy(page, actions, focus, onSources, onMore, Modifier.padding(start = VelvetSpacing.tvEdge))
        }
    }
}

/**
 * The panels over the page: the sources, and what "⋯" offers. [panel] is read here alone, so opening one recomposes
 * nothing behind it. [onClose] puts it away.
 */
@Composable
private fun TvTitlePanels(
    page: DetailUiState.Loaded,
    actions: DetailActions,
    panel: MutableState<Panel?>,
    onClose: (Panel) -> Unit,
) {
    val open = panel.value
    val pick = remember { FocusRequester() }
    val found = page.sources.content as? SourcesContent.Found
    val close by rememberUpdatedState(onClose)
    TvSidePanel(
        open = open == Panel.Sources,
        onClose = { close(Panel.Sources) },
        backdrop = null,
        entry = pick.takeIf { found?.rows?.firstOrNull()?.isPick == true },
    ) {
        // The release is taken before the panel goes: closing it hands the list back to Play.
        val told =
            remember(actions) {
                TvSourcesActions(actions::onSourceFilter, actions::onRetry) { key ->
                    actions.onChooseSource(key)
                    close(Panel.Sources)
                }
            }
        TvSourcesPanel(page.sources, open = open == Panel.Sources, pick, told)
    }
    val menu = rememberMenuItems(page.menu)
    TvSidePanel(open = open == Panel.Menu, onClose = { close(Panel.Menu) }, backdrop = null) {
        TvMenuPanel(page.title.name, menu) { item ->
            actions.onAction(item.action)
            close(Panel.Menu)
        }
    }
}

/** Where focus goes once a panel has let it go; plain state, written by a click, read by an effect. */
private class FocusReturn {
    var to by mutableStateOf<FocusRequester?>(null)
}

/** The episode whose sources a long press asked for until the page has them, and whether the panel is its. */
private class EpisodeAsk {
    var asked by mutableStateOf<String?>(null)
    var open by mutableStateOf(false)
}

/**
 * A long press on an episode raises its sources once the page says they are that episode's ([shown]), so the panel
 * never shows another's; Back then returns to the episode ([EpisodeAsk.open]). [raise] opens the panel.
 */
@Composable
private fun rememberEpisodeAsk(shown: String?, raise: () -> Unit): EpisodeAsk {
    val ask = remember { EpisodeAsk() }
    val raising = rememberUpdatedState(raise)
    LaunchedEffect(ask.asked, shown) {
        val episode = ask.asked ?: return@LaunchedEffect
        if (episode == shown) {
            ask.asked = null
            ask.open = true
            raising.value()
        }
    }
    return ask
}

/** The title did not load: say so, with Try again focused. */
@Composable
private fun TvFailed(actions: DetailActions) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        retry.requestFocus()
    }
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Column(
        Modifier.padding(VelvetSpacing.tvOverscan).width(MessageWidth),
        verticalArrangement = Arrangement.spacedBy(MessageGap),
    ) {
        BasicText(stringResource(R.string.detail_failed_title), style = type.title, color = { colors.fg })
        BasicText(stringResource(R.string.detail_failed_body), style = type.story, color = { colors.fgDim })
        TvPillButton(
            stringResource(UiR.string.sources_try_again),
            actions::onRetry,
            Modifier.focusRequester(retry).testTag("btn:retry"),
            kind = ButtonKind.Primary,
        )
    }
}
