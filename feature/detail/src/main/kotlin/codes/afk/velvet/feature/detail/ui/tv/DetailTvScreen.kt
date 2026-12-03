package codes.afk.velvet.feature.detail.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.ArtShades
import codes.afk.velvet.core.designsystem.component.ButtonStyle
import codes.afk.velvet.core.designsystem.component.HeroArt
import codes.afk.velvet.core.designsystem.component.ShadeEdge
import codes.afk.velvet.core.designsystem.component.artShade
import codes.afk.velvet.core.designsystem.frost.backdropSource
import codes.afk.velvet.core.designsystem.frost.rememberBackdrop
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvButton
import codes.afk.velvet.core.designsystem.tv.TvSidePanel
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.ui.ArtworkDecoding
import codes.afk.velvet.core.ui.rememberArtwork
import codes.afk.velvet.feature.detail.CastUi
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.SourcesContent
import codes.afk.velvet.feature.detail.ui.rememberMenuItems

// The TV Title mock's `.art`: 760 by 470 at the top right, anchored 60 % 30 %.
private val ArtWidth = 760.dp
private val ArtHeight = 470.dp
private val ArtAlignment = BiasAlignment(horizontalBias = .2f, verticalBias = -.4f)
private val RowsTop = 24.dp
private val MessageWidth = 520.dp

/** Which panel is over the page. */
private enum class Panel {
    Sources,
    Menu,
}

/**
 * A title's page on TV, the TV Title mock: the art at the top right under a shade from the left, the words, the actions
 * (focus starts on Play), then the episodes of a series and more of the genre, in a column that scrolls as focus moves
 * down. Sources and "⋯" open a panel from the right; Back closes it and focus returns to the button that opened it.
 * [openSources] opens the sources at once (the player's "Choose another").
 */
@Composable
internal fun DetailTvScreen(
    state: DetailUiState,
    actions: DetailActions,
    modifier: Modifier = Modifier,
    openSources: Boolean = false,
) {
    Box(modifier.fillMaxSize().background(VelvetColors.page).testTag("screen:detail")) {
        when (state) {
            is DetailUiState.Loaded -> TvTitlePage(state, actions, openSources)
            DetailUiState.Failed -> TvFailed(actions)
            DetailUiState.Loading -> Unit
        }
    }
}

@Composable
private fun TvTitlePage(page: DetailUiState.Loaded, actions: DetailActions, openSources: Boolean) {
    val backdrop = rememberBackdrop()
    val focus = remember { TvTitleFocus() }
    val pick = remember { FocusRequester() }
    var panel by rememberSaveable { mutableStateOf(if (openSources) Panel.Sources else null) }
    val menu = rememberMenuItems(page.menu)
    LaunchedEffect(Unit) {
        withFrameNanos {}
        if (panel == null) focus.play.requestFocus()
    }
    // Focus goes back to the button that opened a panel once the panel has let it go, a frame after it closes.
    var returnTo by remember { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(returnTo) {
        val target = returnTo ?: return@LaunchedEffect
        withFrameNanos {}
        target.requestFocus()
        returnTo = null
    }
    val episode = rememberEpisodeAsk(page.sources.videoId) { panel = Panel.Sources }
    val people = (page.cast as? CastUi.People)?.members
    val cast = rememberCastReturn(people != null, focus.cast, actions)
    val close: (Panel) -> Unit = { closing ->
        panel = null
        if (closing == Panel.Sources) actions.onSourcesOf(null)
        returnTo =
            when {
                closing != Panel.Sources -> focus.more
                episode.open -> focus.episodes
                else -> focus.sources
            }
        episode.open = false
    }
    Box(Modifier.fillMaxSize().backdropSource(backdrop)) {
        TvTitleArt(page.title.art)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            TvTitleCopy(
                page,
                actions,
                focus,
                onSources = { panel = Panel.Sources },
                onMore = { panel = Panel.Menu }.takeIf { menu.isNotEmpty() },
                modifier = Modifier.padding(start = VelvetSpacing.tvEdge),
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
                    modifier = Modifier.padding(top = RowsTop),
                )
            }
            people?.let { TvCastRow(it, cast.open, cast.person, focus.cast, Modifier.padding(top = RowsTop)) }
            page.more?.let { TvMoreRow(it, actions, Modifier.padding(top = RowsTop)) }
        }
    }
    val found = page.sources.content as? SourcesContent.Found
    TvSidePanel(
        open = panel == Panel.Sources,
        onClose = { close(Panel.Sources) },
        backdrop = backdrop,
        entry = pick.takeIf { found?.rows?.firstOrNull()?.isPick == true },
    ) {
        TvSourcesPanel(page.sources, actions, pick) { key ->
            // The release is taken before the panel goes: closing it hands the list back to Play.
            actions.onChooseSource(key)
            close(Panel.Sources)
        }
    }
    TvSidePanel(open = panel == Panel.Menu, onClose = { close(Panel.Menu) }, backdrop = backdrop) {
        TvMenuPanel(page.title.name, menu) { item ->
            actions.onAction(item.action)
            close(Panel.Menu)
        }
    }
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

/** The person whose page was opened from the cast's row, kept while the viewer is there, and how to open one. */
private class CastReturn(val person: Int?, val open: (CastMember) -> Unit)

/**
 * Opens a person's page, and has focus back on them in the cast's row ([focus]) when the viewer returns from it, once
 * the row is [there] again.
 */
@Composable
private fun rememberCastReturn(there: Boolean, focus: FocusRequester, actions: DetailActions): CastReturn {
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(there) {
        if (!there || opened == null) return@LaunchedEffect
        // Play takes focus a frame after the page comes; the person has it a frame after that.
        withFrameNanos {}
        withFrameNanos {}
        focus.requestFocus()
        opened = null
    }
    return CastReturn(opened) { person ->
        opened = person.personId
        actions.onOpenPerson(person)
    }
}

/** The art at the top right, fading into the page to its left and at its foot, behind the words. */
@Composable
private fun TvTitleArt(url: String?) {
    if (url == null) return
    Box(Modifier.fillMaxSize()) {
        // The picture fades into the page from its own left edge and at its foot (`.art`'s masks).
        BoxWithConstraints(
            Modifier.align(Alignment.TopEnd)
                .size(ArtWidth, ArtHeight)
                .artShade(ShadeEdge.Left, ArtShades.TvLeft)
                .artShade(ShadeEdge.Bottom, ArtShades.TvBottom)
        ) {
            HeroArt(
                rememberArtwork(url, maxWidth, maxHeight, ArtworkDecoding.Backdrop, arrives = true),
                soft = ArtShades.TvSoft,
                modifier = Modifier.fillMaxSize(),
                alignment = ArtAlignment,
            )
        }
    }
}

/** The title did not load: say so, with Try again focused. */
@Composable
private fun TvFailed(actions: DetailActions) {
    val retry = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        retry.requestFocus()
    }
    val type = VelvetTheme.typography
    Column(
        Modifier.padding(VelvetSpacing.tvOverscan).width(MessageWidth),
        verticalArrangement = Arrangement.spacedBy(VelvetSpacing.md),
    ) {
        BasicText(stringResource(R.string.detail_failed_title), style = type.pageTitle)
        BasicText(stringResource(R.string.detail_failed_body), style = type.body)
        TvButton(
            stringResource(R.string.detail_try_again),
            actions::onRetry,
            Modifier.focusRequester(retry).testTag("btn:retry"),
            style = ButtonStyle.Primary,
        )
    }
}
