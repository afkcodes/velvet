package codes.afk.velvet.feature.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.feature.detail.ui.DetailPlaceholderScreen

/** The page of title [id] (of [type], the add-on protocol's name) on the phone. */
@Composable
public fun DetailPhoneRoute(type: String, id: String, navigation: DetailNavigation, modifier: Modifier = Modifier) {
    DetailHost(DetailRequest(ContentType(type), id), navigation, modifier) { state, actions, screenModifier ->
        DetailPlaceholderScreen(state, actions, screenModifier)
    }
}

/** The page of title [id] on TV. */
@Composable
public fun DetailTvRoute(type: String, id: String, navigation: DetailNavigation, modifier: Modifier = Modifier) {
    DetailHost(DetailRequest(ContentType(type), id), navigation, modifier) { state, actions, screenModifier ->
        DetailPlaceholderScreen(state, actions, screenModifier)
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

                override fun onSeason(number: Int) = viewModel.onSeason(number)

                override fun onToggleMyList() = viewModel.onToggleMyList()

                override fun onOpenTitle(title: MetaPreview) = navigation.onOpenTitle(title.type, title.id)

                override fun onDismissNothingToPlay() = viewModel.onStartHandled()

                override fun onRetry() = viewModel.retry()

                override fun onBack() = navigation.onBack()
            }
        }
    val opening =
        (state as? DetailUiState.Loaded)?.let { page -> (page.starting as? Starting.Open)?.to(page.title.name) }
    LaunchedEffect(opening) {
        val (open, name) = opening ?: return@LaunchedEffect
        navigation.onOpenPlayer(request.type.value, open.videoId, name)
        viewModel.onStartHandled()
    }
    screen(state, actions, modifier)
}

@Composable
private fun detailViewModel(request: DetailRequest): DetailViewModel =
    hiltViewModel<DetailViewModel, DetailViewModel.Factory>(creationCallback = { it.create(request) })
