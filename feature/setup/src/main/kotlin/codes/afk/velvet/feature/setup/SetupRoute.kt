package codes.afk.velvet.feature.setup

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.feature.setup.ui.SetupPhoneScreen
import codes.afk.velvet.feature.setup.ui.SetupTvScreen

/** The first-run screen on TV. [onContinue] is called when the user is done adding add-ons: open Home. */
@Composable
public fun SetupTvRoute(onContinue: () -> Unit, modifier: Modifier = Modifier) {
    SetupTv(onContinue, modifier)
}

/** The first-run screen on the phone. [onContinue] is called when the user is done adding add-ons: open Home. */
@Composable
public fun SetupPhoneRoute(onContinue: () -> Unit, modifier: Modifier = Modifier) {
    SetupPhone(onContinue, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun SetupTv(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    SetupTvScreen(
        state = state,
        onAdd = viewModel::onAdd,
        onToggleAiostreams = viewModel::onToggleAiostreams,
        onLinkChange = viewModel::onLinkChange,
        onContinue = onContinue,
        modifier = modifier,
    )
}

@Composable
internal fun SetupPhone(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SetupViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    SetupPhoneScreen(
        state = state,
        onAdd = viewModel::onAdd,
        onToggleAiostreams = viewModel::onToggleAiostreams,
        onLinkChange = viewModel::onLinkChange,
        onContinue = onContinue,
        modifier = modifier,
    )
}
