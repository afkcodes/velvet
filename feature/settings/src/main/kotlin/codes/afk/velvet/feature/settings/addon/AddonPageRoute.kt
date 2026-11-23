package codes.afk.velvet.feature.settings.addon

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.feature.settings.addon.ui.phone.AddonPagePhoneScreen

/** One add-on's own page on the phone: [addon] is its key (a hash, never its link). */
@Composable
public fun AddonPagePhoneRoute(addon: String, navigation: AddonPageNavigation, modifier: Modifier = Modifier) {
    AddonPagePhone(AddonPageRequest(AddonKey(addon)), navigation, modifier)
}

// The ViewModel is internal, so the public route above hands it over as a default argument of this.
@Composable
internal fun AddonPagePhone(
    request: AddonPageRequest,
    navigation: AddonPageNavigation,
    modifier: Modifier = Modifier,
    viewModel: AddonPageViewModel =
        hiltViewModel<AddonPageViewModel, AddonPageViewModel.Factory>(creationCallback = { it.create(request) }),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object : AddonPageActions {
                override fun onEnabled(enabled: Boolean) = viewModel.onEnabled(enabled)

                override fun onCheck() = viewModel.onCheck()

                override fun onRemove() = viewModel.onRemove()

                override fun onProblemShown() = viewModel.onProblemShown()

                override fun onBack() = navigation.onBack()
            }
        }
    AddonPagePhoneScreen(state, actions, modifier)
}
