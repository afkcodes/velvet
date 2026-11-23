package codes.afk.velvet.feature.detail.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetSpacing
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.detail.DetailActions
import codes.afk.velvet.feature.detail.DetailUiState
import codes.afk.velvet.feature.detail.EpisodeProgress
import codes.afk.velvet.feature.detail.EpisodesUi
import codes.afk.velvet.feature.detail.R
import codes.afk.velvet.feature.detail.SourcesContent
import codes.afk.velvet.feature.detail.Starting

/**
 * A plain page with every action of a title's page, so the way from Home through a title to the player can be walked
 * before the designed layouts land, which replace it. The app reaches it from debug builds only. Nothing about the look
 * is decided here.
 */
@Composable
internal fun DetailPlaceholderScreen(state: DetailUiState, actions: DetailActions, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier.fillMaxSize().background(VelvetColors.page).systemBarsPadding(),
        contentPadding = PaddingValues(VelvetSpacing.xl),
    ) {
        item(key = "back") { Line(stringResource(R.string.detail_back), onClick = actions::onBack) }
        when (state) {
            DetailUiState.Loading -> item(key = "loading") { Line(stringResource(R.string.detail_loading)) }
            DetailUiState.Failed -> {
                item(key = "failed") { Line(stringResource(R.string.detail_failed)) }
                item(key = "retry") { Line(stringResource(R.string.detail_retry), onClick = actions::onRetry) }
            }
            is DetailUiState.Loaded -> loaded(state, actions)
        }
    }
}

private fun LazyListScope.loaded(state: DetailUiState.Loaded, actions: DetailActions) {
    item(key = "title") {
        val facts = listOfNotNull(state.title.rating) + state.title.facts + state.badges
        Line("${state.title.kicker} · ${state.title.name}\n${facts.joinToString(" · ")}")
    }
    state.play?.let { play ->
        item(key = "play") { Line(listOfNotNull(play.label, play.line).joinToString(" · "), onClick = actions::onPlay) }
    }
    item(key = "starting") { StartingLine(state.starting, actions) }
    item(key = "list") {
        val label = if (state.onMyList) R.string.detail_on_my_list else R.string.detail_add_to_my_list
        Line(stringResource(label), onClick = actions::onToggleMyList)
    }
    item(key = "about") {
        Line(
            listOfNotNull(state.about.overview)
                .plus(state.about.facts.map { "${it.label}: ${it.value}" })
                .joinToString("\n")
        )
    }
    state.episodes?.let { episodes(it, actions) }
    sources(state, actions)
    state.more?.let { more ->
        item(key = "more") { Line(more.heading) }
        items(more.titles, key = { "more:${it.id}" }, contentType = { "more" }) { title ->
            Line(title.name, onClick = { actions.onOpenTitle(title) })
        }
    }
}

private fun LazyListScope.episodes(episodes: EpisodesUi, actions: DetailActions) {
    items(episodes.seasons, key = { "season:${it.number}" }, contentType = { "season" }) { season ->
        val mark = if (season.number == episodes.season) " ●" else ""
        Line(season.label + mark, onClick = { actions.onSeason(season.number) })
    }
    items(episodes.episodes, key = { it.videoId }, contentType = { "episode" }) { episode ->
        val progress =
            when (val watched = episode.progress) {
                EpisodeProgress.Unwatched -> null
                EpisodeProgress.Watched -> "✓"
                is EpisodeProgress.InProgress -> watched.timeLeft
            }
        Line(
            listOfNotNull("${episode.number}. ${episode.title}", episode.meta, progress).joinToString(" · "),
            onClick = { actions.onPlayEpisode(episode.videoId) }.takeIf { episode.isOut },
        )
    }
}

private fun LazyListScope.sources(state: DetailUiState.Loaded, actions: DetailActions) {
    item(key = "sources") { Line("${stringResource(R.string.detail_sources)} · ${state.sources.subject}") }
    when (val content = state.sources.content) {
        SourcesContent.Searching -> item(key = "searching") { Line(stringResource(R.string.detail_searching)) }
        is SourcesContent.NoneFound -> item(key = "none") { Line(content.notices.joinToString("\n")) }
        is SourcesContent.Failed -> item(key = "none") { Line(content.notices.joinToString("\n")) }
        is SourcesContent.Found -> {
            items(content.filters, key = { "filter:${it.label}" }, contentType = { "filter" }) { filter ->
                val mark = if (filter.selected) " ●" else ""
                Line("${filter.label} ${filter.count}$mark", onClick = { actions.onSourceFilter(filter.filter) })
            }
            items(content.rows, key = { it.key }, contentType = { "source" }) { row ->
                val size = row.size?.let { "${it.value} ${it.unit}" }
                val text = listOfNotNull(row.badges.joinToString(" "), size, row.name, "${row.status} · ${row.via}")
                Line(
                    (if (row.isPick) "▶ " else "") + text.joinToString("\n"),
                    onClick = { actions.onChooseSource(row.key) },
                )
            }
        }
    }
}

@Composable
private fun StartingLine(starting: Starting?, actions: DetailActions) {
    when (starting) {
        is Starting.Finding -> Line(stringResource(R.string.detail_finding))
        is Starting.NothingToPlay ->
            Line(stringResource(R.string.detail_nothing_to_play), onClick = actions::onDismissNothingToPlay)
        is Starting.Open,
        null -> Unit
    }
}

@Composable
private fun Line(text: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val clickable = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    BasicText(
        text,
        modifier.fillMaxWidth().then(clickable).padding(vertical = VelvetSpacing.sm),
        style = VelvetTheme.typography.body,
    )
}
