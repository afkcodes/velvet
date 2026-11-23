package codes.afk.velvet.feature.home.seeall

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.data.CardMenuControls
import codes.afk.velvet.core.data.cardMenuControls
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.CatalogKey
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.ui.art
import codes.afk.velvet.feature.home.seeall.ui.SeeAllPhoneScreen

/**
 * One catalog in full on the phone: [addon] is the add-on's key (a hash, never its link), [type] the protocol's name
 * for the content type, [catalogId] the catalog's id and [genre] the genre it opens on (null for all of it).
 */
@Composable
public fun SeeAllPhoneRoute(
    addon: String,
    type: String,
    catalogId: String,
    navigation: SeeAllNavigation,
    modifier: Modifier = Modifier,
    genre: String? = null,
) {
    SeeAllPhone(SeeAllRequest(CatalogKey(AddonKey(addon), ContentType(type), catalogId), genre), navigation, modifier)
}

// The ViewModel is internal, so the public route above hands it over as a default argument of this.
@Composable
internal fun SeeAllPhone(
    request: SeeAllRequest,
    navigation: SeeAllNavigation,
    modifier: Modifier = Modifier,
    viewModel: SeeAllViewModel =
        hiltViewModel<SeeAllViewModel, SeeAllViewModel.Factory>(creationCallback = { it.create(request) }),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object :
                SeeAllActions,
                CardMenuControls by cardMenuControls(
                    viewModel.menu,
                    { type, titleId -> navigation.onOpenTitle(type, titleId, null) },
                    navigation.onPlayTitle,
                    navigation.onResume,
                ) {
                override fun onSelectGenre(genre: String?) = viewModel.onSelectGenre(genre)

                override fun onVisible(lastVisibleIndex: Int) = viewModel.onVisible(lastVisibleIndex)

                override fun onRetry() = viewModel.onRetry()

                override fun onOpen(title: MetaPreview) = navigation.onOpenTitle(title.type, title.id, title.art.cover)

                override fun onBack() = navigation.onBack()
            }
        }
    SeeAllPhoneScreen(state, actions, modifier)
}
