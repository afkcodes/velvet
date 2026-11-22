package codes.afk.velvet.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.library.ui.phone.LibraryPhoneScreen
import codes.afk.velvet.feature.library.ui.tv.LibraryTvScreen
import kotlinx.collections.immutable.ImmutableList

/** Hands the calls that change the Library to the ViewModel, and those that leave it to the app. */
private class RouteActions(private val model: LibraryViewModel, private val navigation: LibraryNavigation) :
    LibraryActions {
    override fun onSelectList(list: LibraryList) = model.onSelectList(list)

    override fun onNextFilter() = model.onNextFilter()

    override fun onNextSort() = model.onNextSort()

    override fun onOpen(poster: LibraryPoster) {
        // What the viewer was in is resumed; anything else opens the title.
        if (poster.videoId != null) navigation.onResume(poster.type, poster.videoId)
        else navigation.onOpenTitle(poster.type, poster.id)
    }

    override fun onRemoveFromWatchlist(poster: LibraryPoster) = model.onRemoveFromWatchlist(poster)
}

/** The Library on the phone. The bottom navigation belongs to the app. */
@Composable
public fun LibraryPhoneRoute(navigation: LibraryNavigation, modifier: Modifier = Modifier) {
    LibraryPhone(navigation, modifier)
}

/** The Library on TV. [destinations] are the pages of the top bar. */
@Composable
public fun LibraryTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: LibraryNavigation,
    modifier: Modifier = Modifier,
) {
    LibraryTv(destinations, navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun LibraryPhone(
    navigation: LibraryNavigation,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel, navigation) }
    LibraryPhoneScreen(state, actions, modifier)
}

@Composable
internal fun LibraryTv(
    destinations: ImmutableList<TopDestination>,
    navigation: LibraryNavigation,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel, navigation) }
    LibraryTvScreen(state, destinations, actions, navigation.onSelectDestination, modifier)
}
