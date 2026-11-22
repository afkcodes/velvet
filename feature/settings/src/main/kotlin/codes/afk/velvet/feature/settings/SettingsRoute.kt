package codes.afk.velvet.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.model.TvFocusStyle
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.settings.ui.phone.SettingsPhoneScreen
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.ImmutableList

/** Hands the choices to the ViewModel, and the way to the setup screen to the app. */
private class RouteActions(private val model: SettingsViewModel, private val navigation: SettingsNavigation) :
    SettingsActions {
    override fun onAddAddon() = navigation.onAddAddon()

    override fun onRemoveAddon(key: String) = model.onRemoveAddon(key)

    override fun onMoveAddon(key: String, up: Boolean) = model.onMoveAddon(key, up)

    override fun onQuality(quality: PreferredQuality) = model.onPlayback { it.copy(quality = quality) }

    override fun onAudioLanguage(tag: String?) = model.onPlayback { it.copy(audioLanguage = tag) }

    override fun onSubtitleLanguage(tag: String?) = model.onPlayback { it.copy(subtitleLanguage = tag) }

    override fun onSubtitles(mode: SubtitleMode) = model.onPlayback { it.copy(subtitles = mode) }

    override fun onMatchFrameRate(on: Boolean) = model.onPlayback { it.copy(matchFrameRate = on) }

    override fun onResume(on: Boolean) = model.onPlayback { it.copy(resume = on) }

    override fun onFocusStyle(style: TvFocusStyle) = model.onFocusStyle(style)

    override fun onProblemShown() = model.onProblemShown()
}

/** Settings on the phone. The bottom navigation belongs to the app. */
@Composable
public fun SettingsPhoneRoute(navigation: SettingsNavigation, modifier: Modifier = Modifier) {
    SettingsPhone(navigation, modifier)
}

/** Settings on TV. [destinations] are the pages of the top bar. */
@Composable
public fun SettingsTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
) {
    SettingsTv(destinations, navigation, modifier)
}

// The ViewModel is internal, so the public routes above hand it over as a default argument of these.
@Composable
internal fun SettingsPhone(
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel, navigation) }
    SettingsPhoneScreen(state, actions, modifier)
}

@Composable
internal fun SettingsTv(
    destinations: ImmutableList<TopDestination>,
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions = remember(viewModel, navigation) { RouteActions(viewModel, navigation) }
    SettingsTvScreen(state, destinations, actions, navigation.onSelectDestination, modifier)
}
