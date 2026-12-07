package codes.afk.velvet.feature.settings.addons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.feature.settings.addons.ui.phone.AddonsPhoneScreen

/** Settings › Add-ons on the phone, pushed over Settings from its Add-ons row. */
@Composable
public fun AddonsPhoneRoute(navigation: AddonsNavigation, modifier: Modifier = Modifier) {
    AddonsPhone(navigation, modifier)
}

// The ViewModel is internal, so the public route above hands it over as a default argument of this.
@Composable
internal fun AddonsPhone(
    navigation: AddonsNavigation,
    modifier: Modifier = Modifier,
    viewModel: AddonsViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object : AddonsActions {
                override fun onOpenAddon(key: String) = navigation.onOpenAddon(key)

                override fun onAddAddon() = navigation.onAddAddon()

                override fun onRemoveAddon(key: String) = viewModel.onRemoveAddon(key)

                override fun onMoveAddon(key: String, up: Boolean) = viewModel.onMoveAddon(key, up)

                override fun onProblemShown() = viewModel.onProblemShown()
            }
        }
    AddonsPhoneScreen(state, actions, navigation.onBack, modifier)
}
