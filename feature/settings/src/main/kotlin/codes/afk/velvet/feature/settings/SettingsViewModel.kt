package codes.afk.velvet.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.TmdbKeyRepository
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.network.AppVersion
import codes.afk.velvet.core.playback.StorageBuffer
import codes.afk.velvet.feature.settings.cast.CastKeyActions
import codes.afk.velvet.feature.settings.cast.CastKeyModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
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
    private val storage: StorageBuffer,
    castKeys: TmdbKeyRepository,
    @AppVersion private val version: String,
) : ViewModel() {
    private val session = MutableStateFlow(Session())
    private val castKeyModel = CastKeyModel(castKeys, viewModelScope)
    private val addonList = AddonList(addons)

    /** What the viewer does with their TMDB token. */
    val castKey: CastKeyActions = castKeyModel

    val state: StateFlow<SettingsUiState> =
        combine(
                addonList.rows(session.map { it.noAnswers }.distinctUntilChanged()),
                preferences.preferences,
                session,
                combine(storage.state, castKeyModel.state, ::Pair),
            ) { rows, chosen, session, (stored, castKey) ->
                SettingsUiState(
                    addons = rows,
                    isRefreshing = session.isRefreshing,
                    playback = chosen.playback,
                    appearance = chosen.appearance,
                    subtitleStyle = chosen.subtitleStyle,
                    storage = stored,
                    castKey = castKey,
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
        // Opening Settings asks every add-on again, so what it says of them (the phone's Add-ons row, the TV's pane)
        // is current. The phone's Add-ons page, opened from here, does not ask again.
        viewModelScope.launch {
            session.update { it.copy(isRefreshing = true) }
            val outcome = addons.refreshManifests(force = true)
            session.update { it.copy(isRefreshing = false, noAnswers = outcome is Outcome.Failure) }
        }
        viewModelScope.launch { storage.refresh() }
    }

    fun onRemoveAddon(key: String) {
        changeAddons { addonList.remove(key) }
    }

    /** Moves the add-on one place up (toward the first, whose streams are asked first) or down. */
    fun onMoveAddon(key: String, up: Boolean) {
        changeAddons { addonList.move(key, up) }
    }

    /**
     * Changes the playback choices to what [change] makes of them: the quality, the audio and subtitle languages (a BCP
     * 47 tag such as `en`; null follows the device's language), when subtitles show, frame rate matching, resuming, the
     * storage buffer's size and parallel downloading.
     */
    fun onPlayback(change: (PlaybackPreferences) -> PlaybackPreferences) {
        viewModelScope.launch { report(preferences.updatePlayback(change), SettingsProblem.CouldNotSave) }
    }

    /** Empties the storage buffer; it says so while a film plays, and keeps it then. */
    fun onClearStorage() {
        viewModelScope.launch { storage.clear() }
    }

    /** Draws Velvet on [paper]: Ink, Charcoal or the light Paper. */
    fun onPaper(paper: PaperChoice) {
        viewModelScope.launch {
            report(preferences.updateAppearance { it.copy(paper = paper) }, SettingsProblem.CouldNotSave)
        }
    }

    /** Marks focus, what is chosen and progress in [accent]. */
    fun onAccent(accent: AccentChoice) {
        viewModelScope.launch {
            report(preferences.updateAppearance { it.copy(accent = accent) }, SettingsProblem.CouldNotSave)
        }
    }

    /** The screen has told the viewer about the problem. */
    fun onProblemShown() {
        session.update { it.copy(problem = null) }
    }

    /** Runs [change]: null when the add-on is no longer listed, which changes nothing and says nothing. */
    private fun changeAddons(change: suspend () -> Outcome<Unit>?) {
        viewModelScope.launch { change()?.let { report(it, SettingsProblem.CouldNotChangeAddons) } }
    }

    private fun report(outcome: Outcome<Unit>, problem: SettingsProblem) {
        if (outcome is Outcome.Failure) session.update { it.copy(problem = problem) }
    }
}
