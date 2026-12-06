package codes.afk.velvet.feature.setup

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.feature.setup.ui.SetupPhoneScreen
import codes.afk.velvet.feature.setup.ui.SetupTvScreen

/** The first-run screen on TV. */
@Composable
public fun SetupTvRoute(navigation: SetupNavigation, modifier: Modifier = Modifier) {
    SetupTv(navigation, modifier)
}

/** The first-run screen on the phone. */
@Composable
public fun SetupPhoneRoute(navigation: SetupNavigation, modifier: Modifier = Modifier) {
    SetupPhone(navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun SetupTv(
    navigation: SetupNavigation,
    modifier: Modifier = Modifier,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    SetupTvScreen(
        state = state,
        onAdd = viewModel::onAdd,
        onToggleAiostreams = viewModel::onToggleAiostreams,
        onLinkChange = viewModel::onLinkChange,
        onContinue = navigation.onContinue,
        onOpenSettings = navigation.onOpenSettings,
        onRestore = navigation.onRestore,
        modifier = modifier,
    )
}

@Composable
internal fun SetupPhone(
    navigation: SetupNavigation,
    modifier: Modifier = Modifier,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    SetupPhoneScreen(
        state = state,
        onAdd = viewModel::onAdd,
        onToggleAiostreams = viewModel::onToggleAiostreams,
        onLinkChange = viewModel::onLinkChange,
        onContinue = navigation.onContinue,
        onOpenSettings = navigation.onOpenSettings,
        onRestore = navigation.onRestore,
        modifier = modifier,
    )
}
