package codes.afk.velvet.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import kotlinx.collections.immutable.ImmutableList

/** Hands the calls that change Home to the ViewModel, and those that leave it to the app. */
private class RouteActions(
    private val continueFocused: (ContinueCardModel) -> Unit,
    private val titleFocused: (RowUi, MetaPreview) -> Unit,
    private val loadMore: (String) -> Unit,
    private val toggleWatchlist: (ContentType, String) -> Unit,
    private val navigation: HomeNavigation,
) : HomeActions {
    override fun onContinueFocused(card: ContinueCardModel) = continueFocused(card)

    override fun onTitleFocused(row: RowUi, title: MetaPreview) = titleFocused(row, title)

    override fun onLoadMore(rowKey: String) = loadMore(rowKey)

    override fun onOpenTitle(type: ContentType, titleId: String) = navigation.onOpenTitle(type, titleId)

    override fun onPlayTitle(type: ContentType, titleId: String) = navigation.onPlayTitle(type, titleId)

    override fun onResume(type: ContentType, videoId: String) = navigation.onResume(type, videoId)

    override val onSeeAll: ((RowUi) -> Unit)? = navigation.onSeeAll?.let { seeAll -> { row: RowUi -> seeAll(row.key) } }

    // The watchlist is kept by Home itself, so the plus is always there; the app need not supply the hook.
    override val onToggleWatchlist: ((ContentType, String) -> Unit)? = navigation.onToggleWatchlist ?: toggleWatchlist

    override fun onAddAddon() = navigation.onAddAddon()
}

/** Home on TV. [destinations] are the pages the top navigation offers: only those that exist. */
@Composable
public fun HomeTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: HomeNavigation,
    modifier: Modifier = Modifier,
) {
    HomeTv(destinations, navigation, modifier)
}

/** Home on the phone. The bottom navigation belongs to the app, so there is nothing to navigate from here. */
@Composable
public fun HomePhoneRoute(navigation: HomeNavigation, modifier: Modifier = Modifier) {
    HomePhone(navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun HomeTv(
    destinations: ImmutableList<TopDestination>,
    navigation: HomeNavigation,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            RouteActions(
                viewModel::onContinueFocused,
                viewModel::onTitleFocused,
                viewModel::onLoadMore,
                viewModel::onToggleWatchlist,
                navigation,
            )
        }
    // Home, Movies and Series are the tabs of this screen; every other page is the app's to open.
    val onSelect =
        remember(viewModel, navigation) {
            { destination: TopDestination ->
                val tab = HomeTab.entries.firstOrNull { it.destination == destination }
                if (tab != null) viewModel.onTabSelected(tab) else navigation.onSelectDestination(destination)
            }
        }
    // Read once, when the screen comes (back) into being: where focus was the last time it was here.
    val restoreKey = remember(viewModel) { viewModel.lastFocusedKey }
    HomeTvScreen(state, destinations, actions, onSelect, restoreKey, modifier)
}

@Composable
internal fun HomePhone(
    navigation: HomeNavigation,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            RouteActions(
                viewModel::onContinueFocused,
                viewModel::onTitleFocused,
                viewModel::onLoadMore,
                viewModel::onToggleWatchlist,
                navigation,
            )
        }
    HomePhoneScreen(state, actions, modifier)
}
