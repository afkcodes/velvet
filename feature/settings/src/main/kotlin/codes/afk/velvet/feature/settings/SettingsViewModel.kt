package codes.afk.velvet.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.TvFocusStyle
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.network.AppVersion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** What has happened on the screen, apart from what is installed and chosen. */
private data class Session(
    val isRefreshing: Boolean = false,
    /** True when the last refresh got no answer from any add-on. */
    val noAnswers: Boolean = false,
    val problem: SettingsProblem? = null,
)

@HiltViewModel
internal class SettingsViewModel
@Inject
constructor(
    private val addons: AddonRepository,
    private val preferences: PreferencesRepository,
    @AppVersion private val version: String,
) : ViewModel() {
    private val session = MutableStateFlow(Session())

    /** The links of the listed add-ons by key. They are secrets, so they stay here and never reach the state. */
    @Volatile private var urls: Map<String, AddonUrl> = emptyMap()

    val state: StateFlow<SettingsUiState> =
        combine(addons.addons, preferences.preferences, session) { installed, chosen, session ->
                urls = installed.associate { it.key.value to it.url }
                SettingsUiState(
                    addons =
                        installed
                            .mapIndexed { index, addon -> addon.toRow(index, installed.size, session) }
                            .toImmutableList(),
                    isRefreshing = session.isRefreshing,
                    playback = chosen.playback,
                    focusStyle = chosen.focusStyle,
                    version = version,
                    problem = session.problem,
                )
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                SettingsUiState(version = version),
            )

    init {
        // Opening the add-on list asks every add-on again, so what it says about them is current.
        viewModelScope.launch {
            session.update { it.copy(isRefreshing = true) }
            val outcome = addons.refreshManifests(force = true)
            session.update { it.copy(isRefreshing = false, noAnswers = outcome is Outcome.Failure) }
        }
    }

    fun onRemoveAddon(key: String) {
        val url = urls[key] ?: return
        changeAddons { addons.remove(url) }
    }

    /** Moves the add-on one place up (toward the first, whose streams are asked first) or down. */
    fun onMoveAddon(key: String, up: Boolean) {
        val url = urls[key] ?: return
        val index = urls.keys.indexOf(key)
        changeAddons { addons.reorder(url, if (up) index - 1 else index + 1) }
    }

    /**
     * Changes the playback choices to what [change] makes of them: the quality, the audio and subtitle languages (a BCP
     * 47 tag such as `en`; null follows the device's language), when subtitles show, frame rate matching and resuming.
     */
    fun onPlayback(change: (PlaybackPreferences) -> PlaybackPreferences) {
        viewModelScope.launch { report(preferences.updatePlayback(change), SettingsProblem.CouldNotSave) }
    }

    fun onFocusStyle(style: TvFocusStyle) {
        viewModelScope.launch { report(preferences.setFocusStyle(style), SettingsProblem.CouldNotSave) }
    }

    /** The screen has told the viewer about the problem. */
    fun onProblemShown() {
        session.update { it.copy(problem = null) }
    }

    private fun changeAddons(change: suspend () -> Outcome<Unit>) {
        viewModelScope.launch { report(change(), SettingsProblem.CouldNotChangeAddons) }
    }

    private fun report(outcome: Outcome<Unit>, problem: SettingsProblem) {
        if (outcome is Outcome.Failure) session.update { it.copy(problem = problem) }
    }

    private fun Addon.toRow(index: Int, count: Int, session: Session) =
        AddonRow(
            key = key.value,
            name = manifest.name,
            offers = manifest.resources.map { it.kind }.distinct().toImmutableList(),
            status =
                when {
                    session.noAnswers -> AddonStatus.NotAnswering
                    manifest.behaviorHints.configurationRequired -> AddonStatus.NeedsSetup
                    else -> AddonStatus.Ready
                },
            isAiostreams = isAiostreams,
            canMoveUp = index > 0,
            canMoveDown = index < count - 1,
        )
}
