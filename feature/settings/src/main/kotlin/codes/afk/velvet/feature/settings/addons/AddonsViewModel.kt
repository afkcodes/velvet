package codes.afk.velvet.feature.settings.addons

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.feature.settings.AddonList
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/**
 * The phone's Add-ons page: the installed add-ons as Settings lists them ([AddonList]), and moving or removing one.
 * Opening it does not ask the add-ons again: Settings, which it is opened from, has just done so, and every answer is
 * kept in each add-on's health, which the rows follow.
 */
@HiltViewModel
internal class AddonsViewModel @Inject constructor(addons: AddonRepository) : ViewModel() {
    private val list = AddonList(addons)
    private val couldNotChange = MutableStateFlow(false)

    val state: StateFlow<AddonsUiState> =
        combine(list.rows(), couldNotChange) { rows, failed -> AddonsUiState(rows, failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AddonsUiState())

    fun onRemoveAddon(key: String) {
        change { list.remove(key) }
    }

    /** Moves the add-on one place up (toward the first, whose streams are asked first) or down. */
    fun onMoveAddon(key: String, up: Boolean) {
        change { list.move(key, up) }
    }

    /** The screen has said that the add-ons could not be changed. */
    fun onProblemShown() {
        couldNotChange.value = false
    }

    /** Runs [change]: null when the add-on is no longer listed, which changes nothing and says nothing. */
    private fun change(change: suspend () -> Outcome<Unit>?) {
        viewModelScope.launch { if (change() is Outcome.Failure) couldNotChange.value = true }
    }
}
