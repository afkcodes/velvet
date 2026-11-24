package codes.afk.velvet.feature.settings.subtitles

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import codes.afk.velvet.core.model.BoxDarkness
import codes.afk.velvet.core.model.SubtitleColor
import codes.afk.velvet.core.model.SubtitleEdge
import codes.afk.velvet.core.model.SubtitleHeight
import codes.afk.velvet.core.model.SubtitleSize
import codes.afk.velvet.feature.settings.subtitles.ui.phone.SubtitleStylePhoneScreen

/** How subtitles look, on the phone: pushed over Settings from its Subtitles group. */
@Composable
public fun SubtitleStylePhoneRoute(navigation: SubtitleStyleNavigation, modifier: Modifier = Modifier) {
    SubtitleStylePhone(navigation, modifier)
}

// The ViewModel is internal, so the public route above hands it over as a default argument of this.
@Composable
internal fun SubtitleStylePhone(
    navigation: SubtitleStyleNavigation,
    modifier: Modifier = Modifier,
    viewModel: SubtitleStyleViewModel = hiltViewModel(),
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value
    val actions =
        remember(viewModel, navigation) {
            object : SubtitleStyleActions {
                override fun onSize(size: SubtitleSize) = viewModel.onChange { it.copy(size = size) }

                override fun onColor(color: SubtitleColor) = viewModel.onChange { it.copy(color = color) }

                override fun onEdge(edge: SubtitleEdge) = viewModel.onChange { it.copy(edge = edge) }

                override fun onBoxDarkness(darkness: BoxDarkness) = viewModel.onChange {
                    it.copy(boxDarkness = darkness)
                }

                override fun onHeight(height: SubtitleHeight) = viewModel.onChange { it.copy(height = height) }

                override fun onKeepClear(on: Boolean) = viewModel.onChange { it.copy(keepClearOfControls = on) }

                override fun onReset() = viewModel.onReset()

                override fun onProblemShown() = viewModel.onProblemShown()

                override fun onBack() = navigation.onBack()
            }
        }
    SubtitleStylePhoneScreen(state, actions, modifier)
}
