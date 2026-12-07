package codes.afk.velvet.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.PreferencesRepository
import codes.afk.velvet.core.data.TmdbKeyRepository
import codes.afk.velvet.core.model.AccentChoice
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.PaperChoice
import codes.afk.velvet.core.model.PlaybackPreferences
import codes.afk.velvet.core.model.key
import codes.afk.velvet.core.model.offeredKinds
import codes.afk.velvet.core.network.AppVersion
import codes.afk.velvet.core.playback.StorageBuffer
import codes.afk.velvet.feature.settings.cast.CastKeyActions
import codes.afk.velvet.feature.settings.cast.CastKeyModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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

@OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a changed add-on list replaces the health it was watching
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

    /** What the viewer does with their TMDB token. */
    val castKey: CastKeyActions = castKeyModel

    /** The links of the listed add-ons by key. They are secrets, so they stay here and never reach the state. */
    @Volatile private var urls: Map<String, AddonUrl> = emptyMap()

    /** How each installed add-on last answered, by key; an add-on never asked is not in it. */
    private val answering: Flow<Map<String, Boolean>> =
        addons.installed.flatMapLatest { installed ->
            if (installed.isEmpty()) flowOf(emptyMap())
            else
                combine(installed.map { addon -> addons.health(addon.key).map { addon.key.value to it.connected } }) {
                    pairs ->
                    pairs.mapNotNull { (key, connected) -> connected?.let { key to it } }.toMap()
                }
        }

    val state: StateFlow<SettingsUiState> =
        combine(
                addons.installed,
                preferences.preferences,
                session,
                answering,
                combine(storage.state, castKeyModel.state, ::Pair),
            ) { installed, chosen, session, answers, (stored, castKey) ->
                urls = installed.associate { it.key.value to it.url }
                SettingsUiState(
                    addons =
                        installed
                            .mapIndexed { index, addon ->
                                addon.toRow(index, installed.size, session, answers[addon.key.value])
                            }
                            .toImmutableList(),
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
        // Opening the add-on list asks every add-on again, so what it says about them is current.
        viewModelScope.launch {
            session.update { it.copy(isRefreshing = true) }
            val outcome = addons.refreshManifests(force = true)
            session.update { it.copy(isRefreshing = false, noAnswers = outcome is Outcome.Failure) }
        }
        viewModelScope.launch { storage.refresh() }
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

    private fun changeAddons(change: suspend () -> Outcome<Unit>) {
        viewModelScope.launch { report(change(), SettingsProblem.CouldNotChangeAddons) }
    }

    private fun report(outcome: Outcome<Unit>, problem: SettingsProblem) {
        if (outcome is Outcome.Failure) session.update { it.copy(problem = problem) }
    }

    private fun Addon.toRow(index: Int, count: Int, session: Session, answered: Boolean?) =
        AddonRow(
            key = key.value,
            name = manifest.name,
            offers = manifest.offeredKinds().toImmutableList(),
            status =
                when {
                    !isEnabled -> AddonStatus.Off
                    session.noAnswers || answered == false -> AddonStatus.NotAnswering
                    manifest.behaviorHints.configurationRequired -> AddonStatus.NeedsSetup
                    else -> AddonStatus.Ready
                },
            isAiostreams = isAiostreams,
            canMoveUp = index > 0,
            canMoveDown = index < count - 1,
        )
}
