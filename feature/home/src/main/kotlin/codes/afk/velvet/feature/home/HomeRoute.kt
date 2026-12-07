package codes.afk.velvet.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.data.cardMenuControls
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.ContinueCardModel
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.home.ui.phone.HomePhoneScreen
import codes.afk.velvet.feature.home.ui.tv.HomeTvScreen
import kotlinx.collections.immutable.ImmutableList

/** Hands the calls that change Home to the ViewModel, and those that leave it to the app. */
private class RouteActions(private val viewModel: HomeViewModel, private val navigation: HomeNavigation) :
    HomeActions,
    CardMenuControls by cardMenuControls(
        viewModel.menu,
        { type, titleId -> navigation.onOpenTitle(type, titleId, null) },
        navigation.onPlayTitle,
        navigation.onResume,
    ),
    PhoneScreenControls by viewModel.phoneScreen {
    override fun onContinueFocused(card: ContinueCardModel) = viewModel.onContinueFocused(card)

    override fun onTitleFocused(row: RowUi, title: MetaPreview) = viewModel.onTitleFocused(row, title)

    override fun onHeroShown(key: String) = viewModel.onHeroShown(key)

    override fun onLoadMore(rowKey: String) = viewModel.onLoadMore(rowKey)

    override fun onOpenTitle(type: ContentType, titleId: String, cover: String?) =
        navigation.onOpenTitle(type, titleId, cover)

    override fun onPlayTitle(type: ContentType, titleId: String) = navigation.onPlayTitle(type, titleId)

    override fun onResume(type: ContentType, videoId: String) = navigation.onResume(type, videoId)

    override fun onRetry() = viewModel.onRetry()

    override val onSeeAll: ((RowUi) -> Unit)? =
        navigation.onSeeAll?.let { seeAll -> { row: RowUi -> seeAll(row.catalog) } }

    override val onToggleWatchlist: ((ContentType, String) -> Unit)? = navigation.onToggleWatchlist

    override fun onAddAddon() = navigation.onAddAddon()

    override fun onAddCinemeta() = viewModel.onAddCinemeta()

    override fun onOpenSettings() = navigation.onSelectDestination(TopDestination.Settings)
}

/** The actions of the screen, over this ViewModel and the app's navigation. */
internal fun HomeViewModel.actions(navigation: HomeNavigation): HomeActions = RouteActions(this, navigation)

/** Home on TV. [destinations] are the pages the top navigation offers: only those that exist. */
@Composable
public fun HomeTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: HomeNavigation,
    modifier: Modifier = Modifier,
) {
    HomeTv(destinations, navigation, modifier)
}

/** Home on the phone. The tab bar belongs to the app; Home's own top row opens Settings. */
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
    viewModel: HomeViewModel =
        hiltViewModel<HomeViewModel, HomeViewModel.Factory>(creationCallback = { it.create(HomeLayout.Tv) }),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { viewModel.actions(navigation) }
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
    viewModel: HomeViewModel =
        hiltViewModel<HomeViewModel, HomeViewModel.Factory>(creationCallback = { it.create(HomeLayout.Phone) }),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { viewModel.actions(navigation) }
    HomePhoneScreen(state, actions, modifier)
}
