package codes.afk.velvet.feature.search

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.search.ui.phone.SearchPhoneScreen
import codes.afk.velvet.feature.search.ui.tv.SearchTvScreen
import kotlinx.collections.immutable.ImmutableList

/** Hands the calls that change Search to the ViewModel, and the one that leaves it to the app. */
private class RouteActions(private val model: SearchViewModel, private val navigation: SearchNavigation) :
    SearchActions {
    override fun onQueryChange(text: String) = model.onQueryChange(text)

    override fun onClear() = model.onClear()

    override fun onSubmit() = model.onSubmit()

    override fun onOpen(title: MetaPreview) {
        model.onOpenResult()
        navigation.onOpenTitle(title.type, title.id)
    }

    override fun onRecent(text: String) = model.onRecent(text)

    override fun onForgetRecent(text: String) = model.onForgetRecent(text)

    override fun onClearRecent() = model.onClearRecent()
}

/** Search on the phone. The bottom navigation belongs to the app. */
@Composable
public fun SearchPhoneRoute(navigation: SearchNavigation, modifier: Modifier = Modifier) {
    SearchPhone(navigation, modifier)
}

/** Search on TV. [destinations] are the pages of the top bar. */
@Composable
public fun SearchTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: SearchNavigation,
    modifier: Modifier = Modifier,
) {
    SearchTv(destinations, navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun SearchPhone(
    navigation: SearchNavigation,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel, navigation) }
    SearchPhoneScreen(state, actions, modifier)
}

@Composable
internal fun SearchTv(
    destinations: ImmutableList<TopDestination>,
    navigation: SearchNavigation,
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel, navigation) }
    SearchTvScreen(state, destinations, actions, navigation.onSelectDestination, modifier)
}
