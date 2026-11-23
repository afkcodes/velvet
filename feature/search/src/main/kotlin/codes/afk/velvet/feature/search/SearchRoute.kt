package codes.afk.velvet.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.data.cardMenuControls
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.search.ui.phone.SearchPhoneScreen
import codes.afk.velvet.feature.search.ui.tv.SearchTvScreen
import kotlinx.collections.immutable.ImmutableList

/** Search on the phone. The tab bar belongs to the app. */
@Composable
public fun SearchPhoneRoute(navigation: SearchNavigation, modifier: Modifier = Modifier) {
    SearchHost(navigation, modifier) { state, actions, screenModifier ->
        SearchPhoneScreen(state, actions, screenModifier)
    }
}

/** Search on TV. [destinations] are the pages of the top bar. */
@Composable
public fun SearchTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: SearchNavigation,
    modifier: Modifier = Modifier,
) {
    SearchHost(navigation, modifier) { state, actions, screenModifier ->
        SearchTvScreen(state, destinations, actions, navigation.onSelectDestination, screenModifier)
    }
}

/**
 * Reads the ViewModel's state and gives [screen] the calls that change it (the ViewModel's own) and the one that leaves
 * for the app. The ViewModel is internal, so the public routes above get it as a default argument of this.
 */
@Composable
internal fun SearchHost(
    navigation: SearchNavigation,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
    screen: @Composable (SearchUiState, SearchActions, Modifier) -> Unit,
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object :
                SearchActions,
                CardMenuControls by cardMenuControls(
                    viewModel.menu,
                    navigation.onOpenTitle,
                    navigation.onPlayTitle,
                    navigation.onResume,
                ) {
                override fun onQueryChange(text: String) = viewModel.onQueryChange(text)

                override fun onClear() = viewModel.onClear()

                override fun onSubmit() = viewModel.onSubmit()

                override fun onOpen(title: MetaPreview) {
                    viewModel.onOpenResult()
                    navigation.onOpenTitle(title.type, title.id)
                }

                override fun onPlay(title: MetaPreview) {
                    viewModel.onOpenResult()
                    navigation.onPlayTitle(title.type, title.id)
                }

                override fun onToggleTopList() = viewModel.onToggleTopList()

                override fun onRecent(text: String) = viewModel.onRecent(text)

                override fun onSuggestion(text: String) = viewModel.onQueryChange(text)

                override fun onBrowse(tile: BrowseTile) {
                    navigation.onBrowse?.invoke(tile.catalog, tile.genre)
                }

                override fun onRetryMissed() = viewModel.onRetryMissed()

                override fun onForgetRecent(text: String) = viewModel.onForgetRecent(text)

                override fun onClearRecent() = viewModel.onClearRecent()
            }
        }
    screen(state, actions, modifier)
}
