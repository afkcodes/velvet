package codes.afk.velvet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation3.runtime.NavKey
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.model.Appearance
import codes.afk.velvet.core.navigation.Home
import codes.afk.velvet.core.navigation.Setup
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** Decides where the app starts, and keeps the add-ons' manifests fresh behind it. */
@HiltViewModel
internal class AppViewModel
@Inject
constructor(
    private val addons: AddonRepository,
    preferences: PreferencesRepository,
    val launcher: PlayLauncher,
) : ViewModel() {
    /** Setup when no add-on is installed, Home otherwise; null until the installed list has been read. */
    val start: StateFlow<NavKey?> = flow {
        emit(startFor(noAddons = addons.installed.first().isEmpty()))
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** Whether an add-on is installed, as it changes (null until read): the app leaves Setup once there is one. */
    val hasAddons: StateFlow<Boolean?> =
        addons.installed
            .map { it.isNotEmpty() }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /**
     * The paper and accent the viewer chose in Settings; null until the stored choice is read, so the root can wait for
     * it and never flash the wrong paper.
     */
    val appearance: StateFlow<Appearance?> =
        preferences.preferences
            .map { it.appearance }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        // Not forced: manifests fetched within the last hour are left alone, so starting the app often costs nothing.
        viewModelScope.launch { addons.refreshManifests() }
    }
}

internal fun startFor(noAddons: Boolean): NavKey = if (noAddons) Setup() else Home
