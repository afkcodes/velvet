package codes.afk.velvet.feature.streams

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.feature.streams.ui.phone.StreamsPhoneScreen
import codes.afk.velvet.feature.streams.ui.tv.StreamsTvScreen

/** Hands the calls that change the list to the ViewModel, and those that leave it to the app. */
private class RouteActions(
    private val choose: (String) -> Boolean,
    private val retry: () -> Unit,
    private val navigation: StreamsNavigation,
) : StreamsActions {
    override fun onChoose(key: String) {
        // The release is in the holder before the player is asked for, so the player always finds it.
        if (choose(key)) navigation.onPlay()
    }

    override fun onRetry() = retry()

    override fun onBack() = navigation.onBack()
}

/** The stream list on the phone for [videoId] (a movie id or an episode id such as `tt0903747:1:1`) of [title]. */
@Composable
public fun StreamsPhoneRoute(
    type: String,
    videoId: String,
    title: String,
    navigation: StreamsNavigation,
    modifier: Modifier = Modifier,
) {
    StreamsPhone(StreamsRequest(ContentType(type), videoId, title), navigation, modifier)
}

/** The stream list on TV. */
@Composable
public fun StreamsTvRoute(
    type: String,
    videoId: String,
    title: String,
    navigation: StreamsNavigation,
    modifier: Modifier = Modifier,
) {
    StreamsTv(StreamsRequest(ContentType(type), videoId, title), navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun StreamsPhone(
    request: StreamsRequest,
    navigation: StreamsNavigation,
    modifier: Modifier = Modifier,
    viewModel: StreamsViewModel = streamsViewModel(request),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel::choose, viewModel::retry, navigation) }
    StreamsPhoneScreen(state, actions, modifier)
}

@Composable
internal fun StreamsTv(
    request: StreamsRequest,
    navigation: StreamsNavigation,
    modifier: Modifier = Modifier,
    viewModel: StreamsViewModel = streamsViewModel(request),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel::choose, viewModel::retry, navigation) }
    StreamsTvScreen(state, actions, modifier)
}

@Composable
private fun streamsViewModel(request: StreamsRequest): StreamsViewModel =
    hiltViewModel<StreamsViewModel, StreamsViewModel.Factory>(creationCallback = { it.create(request) })
