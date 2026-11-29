package codes.afk.velvet.feature.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.data.cardMenuControls
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.library.ui.phone.LibraryPhoneScreen
import codes.afk.velvet.feature.library.ui.tv.LibraryTvScreen
import kotlinx.collections.immutable.ImmutableList

/** The Library on the phone. The tab bar belongs to the app. */
@Composable
public fun LibraryPhoneRoute(navigation: LibraryNavigation, modifier: Modifier = Modifier) {
    LibraryHost(navigation, modifier) { state, actions, screenModifier ->
        LibraryPhoneScreen(state, actions, screenModifier)
    }
}

/** The Library on TV. [destinations] are the pages of the top bar. */
@Composable
public fun LibraryTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: LibraryNavigation,
    modifier: Modifier = Modifier,
) {
    LibraryHost(navigation, modifier) { state, actions, screenModifier ->
        LibraryTvScreen(state, destinations, actions, navigation.onSelectDestination, screenModifier)
    }
}

/**
 * Reads the ViewModel's state and gives [screen] the calls that change it (the ViewModel's own) and those that leave
 * for the app. The ViewModel is internal, so the public routes above get it as a default argument of this.
 */
@Composable
internal fun LibraryHost(
    navigation: LibraryNavigation,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
    screen: @Composable (LibraryUiState, LibraryActions, Modifier) -> Unit,
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object :
                LibraryActions,
                CardMenuControls by cardMenuControls(
                    viewModel.menu,
                    { type, titleId -> navigation.onOpenTitle(type, titleId, null) },
                    navigation.onPlayTitle,
                    navigation.onResume,
                ) {
                override fun onSelectList(list: LibraryList) = viewModel.onSelectList(list)

                override fun onNextFilter() = viewModel.onNextFilter()

                override fun onNextSort() = viewModel.onNextSort()

                override fun onSelectFilter(filter: LibraryFilter) = viewModel.onSelectFilter(filter)

                override fun onResume(card: ContinueCardModel) = navigation.onResume(card.type, card.videoId)

                override fun onOpen(poster: LibraryPoster) {
                    // What the viewer was in plays (the player asks whether to resume); anything else opens the title.
                    if (poster.videoId != null) navigation.onPlayVideo(poster.type, poster.videoId)
                    else navigation.onOpenTitle(poster.type, poster.id, poster.art.cover)
                }

                override fun onRemoveFromWatchlist(poster: LibraryPoster) = viewModel.onRemoveFromWatchlist(poster)
            }
        }
    screen(state, actions, modifier)
}
