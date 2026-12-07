package codes.afk.velvet.feature.detail.person

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.PersonTitle
import codes.afk.velvet.feature.detail.person.ui.phone.PersonPhoneScreen
import codes.afk.velvet.feature.detail.person.ui.phone.PosterOrigins
import codes.afk.velvet.feature.detail.person.ui.tv.PersonTvScreen

/**
 * The page of the person TMDB numbers [id] on the phone; [name] and [photo] are what the cast showed of them. A poster
 * tapped flies into the hero of the page it opens, once that page is found ([PosterOrigins]).
 */
@Composable
public fun PersonPhoneRoute(
    id: Int,
    name: String,
    photo: String?,
    navigation: PersonNavigation,
    modifier: Modifier = Modifier,
) {
    val posters = remember { PosterOrigins() }
    PersonHost(PersonRequest(id, name, photo), navigation, modifier, onOpening = posters::take) {
        state,
        actions,
        screenModifier ->
        PersonPhoneScreen(state, actions, posters, screenModifier)
    }
}

/** The page of the person TMDB numbers [id] on TV; [name] and [photo] are what the cast showed of them. */
@Composable
public fun PersonTvRoute(
    id: Int,
    name: String,
    photo: String?,
    navigation: PersonNavigation,
    modifier: Modifier = Modifier,
) {
    PersonHost(PersonRequest(id, name, photo), navigation, modifier) { state, actions, screenModifier ->
        PersonTvScreen(state, actions, screenModifier)
    }
}

/**
 * Reads the ViewModel's state, and opens a title once its id is known (then tells the ViewModel, so once only);
 * [onOpening] is told just before, so the poster tapped can take its picture for the flight there.
 */
@Composable
internal fun PersonHost(
    request: PersonRequest,
    navigation: PersonNavigation,
    modifier: Modifier = Modifier,
    onOpening: (OpenTitle) -> Unit = {},
    viewModel: PersonViewModel = personViewModel(request),
    screen: @Composable (PersonUiState, PersonActions, Modifier) -> Unit,
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object : PersonActions {
                override fun onOpen(title: PersonTitle) = viewModel.onOpen(title)

                override fun onProblemShown() = viewModel.onProblemShown()

                override fun onRetry() = viewModel.onRetry()

                override fun onBack() = navigation.onBack()
            }
        }
    val opening = rememberUpdatedState(onOpening)
    LaunchedEffect(state.open) {
        val open = state.open ?: return@LaunchedEffect
        opening.value(open)
        navigation.onOpenTitle(open.type, open.id, open.cover)
        viewModel.onOpened()
    }
    screen(state, actions, modifier)
}

@Composable
private fun personViewModel(request: PersonRequest): PersonViewModel =
    hiltViewModel<PersonViewModel, PersonViewModel.Factory>(creationCallback = { it.create(request) })
