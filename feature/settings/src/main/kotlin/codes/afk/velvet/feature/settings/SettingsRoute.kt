package codes.afk.velvet.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.ParallelDownloading
import codes.afk.velvet.core.model.PreferredQuality
import codes.afk.velvet.core.model.StepDownMode
import codes.afk.velvet.core.model.StorageBufferSize
import codes.afk.velvet.core.model.SubtitleMode
import codes.afk.velvet.core.ui.TopDestination
import codes.afk.velvet.feature.settings.appearance.ui.phone.AppearancePhoneScreen
import codes.afk.velvet.feature.settings.cast.CastKeyActions
import codes.afk.velvet.feature.settings.ui.phone.SettingsPhoneScreen
import codes.afk.velvet.feature.settings.ui.tv.SettingsTvScreen
import kotlinx.collections.immutable.ImmutableList

/** Settings on the phone, opened from Home's top row. */
@Composable
public fun SettingsPhoneRoute(navigation: SettingsNavigation, modifier: Modifier = Modifier) {
    SettingsHost(navigation, modifier) { state, actions, screenModifier ->
        SettingsPhoneScreen(state, actions, navigation.onBack, screenModifier)
    }
}

/** Settings on TV. [destinations] are the pages of the top bar. */
@Composable
public fun SettingsTvRoute(
    destinations: ImmutableList<TopDestination>,
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
) {
    SettingsHost(navigation, modifier) { state, actions, screenModifier ->
        SettingsTvScreen(state, destinations, actions, navigation.onSelectDestination, screenModifier)
    }
}

/**
 * Settings › Appearance on the phone, pushed over Settings: the paper and the accent, chosen with Settings' own
 * ViewModel, so the whole app restyles at once.
 */
@Composable
public fun AppearancePhoneRoute(navigation: AppearanceNavigation, modifier: Modifier = Modifier) {
    AppearanceHost(navigation, modifier)
}

@Composable
internal fun AppearanceHost(
    navigation: AppearanceNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val appearance = viewModel.state.collectAsStateWithLifecycle().value.appearance
    val actions =
        remember(viewModel) {
            object : AppearanceActions {
                override fun onPaper(paper: PaperChoice) = viewModel.onPaper(paper)

                override fun onAccent(accent: AccentChoice) = viewModel.onAccent(accent)
            }
        }
    AppearancePhoneScreen(appearance, actions, navigation.onBack, modifier)
}

/**
 * Reads the ViewModel's state and gives [screen] the choices (the ViewModel's own) and the way to the setup screen (the
 * app's). The ViewModel is internal, so the public routes above get it as a default argument of this.
 */
@Composable
internal fun SettingsHost(
    navigation: SettingsNavigation,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
    screen: @Composable (SettingsUiState, SettingsActions, Modifier) -> Unit,
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object : SettingsActions, CastKeyActions by viewModel.castKey {
                override fun onAddAddon() = navigation.onAddAddon()

                override fun onRemoveAddon(key: String) = viewModel.onRemoveAddon(key)

                override fun onMoveAddon(key: String, up: Boolean) = viewModel.onMoveAddon(key, up)

                override fun onQuality(quality: PreferredQuality) = viewModel.onPlayback { it.copy(quality = quality) }

                override fun onAudioLanguage(tag: String?) = viewModel.onPlayback { it.copy(audioLanguage = tag) }

                override fun onSubtitleLanguage(tag: String?) = viewModel.onPlayback { it.copy(subtitleLanguage = tag) }

                override fun onSubtitles(mode: SubtitleMode) = viewModel.onPlayback { it.copy(subtitles = mode) }

                override fun onPlaybackSwitch(switch: PlaybackSwitch, on: Boolean) = viewModel.onPlayback {
                    when (switch) {
                        PlaybackSwitch.MatchFrameRate -> it.copy(matchFrameRate = on)
                        PlaybackSwitch.AskBeforeResuming -> it.copy(askBeforeResuming = on)
                        PlaybackSwitch.FindIntroTimings -> it.copy(findIntroTimings = on)
                    }
                }

                override fun onStepDown(mode: StepDownMode) = viewModel.onPlayback { it.copy(stepDown = mode) }

                override fun onStorageBuffer(size: StorageBufferSize) = viewModel.onPlayback {
                    it.copy(storageBuffer = size)
                }

                override fun onClearStorage() = viewModel.onClearStorage()

                override fun onParallelDownloading(choice: ParallelDownloading) = viewModel.onPlayback {
                    it.copy(parallelDownloading = choice)
                }

                override fun onPaper(paper: PaperChoice) = viewModel.onPaper(paper)

                override fun onAccent(accent: AccentChoice) = viewModel.onAccent(accent)

                override fun onProblemShown() = viewModel.onProblemShown()

                override val onOpenAddon: ((String) -> Unit)? = navigation.onOpenAddon

                override val onOpenBackup: (() -> Unit)? = navigation.onOpenBackup

                override val onOpenSubtitleStyle: (() -> Unit)? = navigation.onOpenSubtitleStyle

                override val onOpenAppearance: (() -> Unit)? = navigation.onOpenAppearance
            }
        }
    screen(state, actions, modifier)
}
