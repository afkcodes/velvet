package codes.afk.velvet.feature.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.designsystem.flight.FlightKey
import codes.afk.velvet.core.model.CastMember
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.art
import codes.afk.velvet.core.ui.sources.SourceFilter
import codes.afk.velvet.feature.detail.ui.phone.DetailPhoneScreen
import codes.afk.velvet.feature.detail.ui.tv.DetailTvScreen

/**
 * The page of title [id] (of [type], the add-on protocol's name) on the phone. [cover] is the picture of the card that
 * opened it, which flies into its hero and stays there until the title's own art arrives; [sourcesFor] is a video whose
 * sources open at once (the player's "Choose another").
 */
@Composable
public fun DetailPhoneRoute(
    type: String,
    id: String,
    navigation: DetailNavigation,
    modifier: Modifier = Modifier,
    cover: String? = null,
    sourcesFor: String? = null,
) {
    DetailHost(DetailRequest(ContentType(type), id, Opening(sourcesFor)), navigation, modifier) {
        state,
        actions,
        screenModifier ->
        DetailPhoneScreen(
            state,
            actions,
            screenModifier,
            cover = cover,
            flight = FlightKey(type, id),
            openSources = sourcesFor != null,
            seeAll = navigation.onSeeAll != null,
        )
    }
}

/** The page of title [id] on TV; [sourcesFor] opens the sources panel of that video at once. */
@Composable
public fun DetailTvRoute(
    type: String,
    id: String,
    navigation: DetailNavigation,
    modifier: Modifier = Modifier,
    sourcesFor: String? = null,
) {
    DetailHost(DetailRequest(ContentType(type), id, Opening(sourcesFor = sourcesFor)), navigation, modifier) {
        state,
        actions,
        screenModifier ->
        DetailTvScreen(state, actions, screenModifier, openSources = sourcesFor != null)
    }
}

/**
 * Reads the ViewModel's state, gives [screen] the calls that change it, and opens the player once a start has handed
 * its release over (then tells the ViewModel, so it happens once). The ViewModel is internal, so the public routes
 * above get it as a default argument of this.
 */
@Composable
internal fun DetailHost(
    request: DetailRequest,
    navigation: DetailNavigation,
    modifier: Modifier = Modifier,
    viewModel: DetailViewModel = detailViewModel(request),
    screen: @Composable (DetailUiState, DetailActions, Modifier) -> Unit,
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    // The calls that change the page go to the ViewModel, those that leave it to the app.
    val actions =
        remember(viewModel, navigation) {
            object : DetailActions {
                override fun onPlay() = viewModel.onPlay()

                override fun onPlayEpisode(videoId: String) = viewModel.onPlayEpisode(videoId)

                override fun onChooseSource(key: String) = viewModel.onChooseSource(key)

                override fun onSourceFilter(filter: SourceFilter) = viewModel.onSourceFilter(filter)

                override fun onSourcesOf(videoId: String?) = viewModel.onSourcesOf(videoId)

                override fun onSeason(number: Int) = viewModel.onSeason(number)

                override fun onAction(action: TitleAction) =
                    if (action is TitleAction.WatchTrailer) navigation.onOpenTrailer(action.youtubeId)
                    else viewModel.onAction(action)

                override fun onOpenTitle(title: MetaPreview) =
                    navigation.onOpenTitle(title.type, title.id, title.art.cover)

                override fun onOpenPerson(person: CastMember) = navigation.onOpenPerson(person)

                override fun onSeeAll(target: SeeAllTarget) {
                    navigation.onSeeAll?.invoke(target.catalog, target.genre)
                }

                override fun onRetry() = viewModel.retry()

                override fun onBack() = navigation.onBack()
            }
        }
    val opening =
        (state as? DetailUiState.Loaded)?.let { page -> (page.starting as? Starting.Open)?.to(page.title.name) }
    LaunchedEffect(opening) {
        val (open, name) = opening ?: return@LaunchedEffect
        navigation.onOpenPlayer(request.type.value, open.videoId, name, open.resume)
        viewModel.onStartHandled()
    }
    screen(state, actions, modifier)
}

@Composable
private fun detailViewModel(request: DetailRequest): DetailViewModel =
    hiltViewModel<DetailViewModel, DetailViewModel.Factory>(creationCallback = { it.create(request) })
