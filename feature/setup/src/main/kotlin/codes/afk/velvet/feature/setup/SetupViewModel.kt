package codes.afk.velvet.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.data.ProgressRepository
import codes.afk.velvet.core.data.WatchlistRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.key
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

/** What the user has done on the screen so far, apart from what is installed. */
private data class Form(
    /** The user's choice; null until they make one, when the default (the first add-on is AIOStreams) applies. */
    val markAiostreams: Boolean? = null,
    val isAdding: Boolean = false,
    val problem: SetupProblem? = null,
)

@HiltViewModel
internal class SetupViewModel
@Inject
constructor(
    private val addons: AddonRepository,
    watchlist: WatchlistRepository,
    progress: ProgressRepository,
) : ViewModel() {
    private val form = MutableStateFlow(Form())

    /** The posters already on the device: nothing is asked of any add-on for them. */
    private val wall: Flow<List<String>> =
        combine(watchlist.items, progress.continueWatching(ProgressRepository.ALL), progress.watched()) {
                saved,
                started,
                finished ->
                wallOf(saved.map { it.poster } + (started + finished).map { it.title.poster })
            }
            .distinctUntilChanged()

    val state: StateFlow<SetupUiState> =
        combine(addons.addons, form, wall) { installed, form, posters ->
                SetupUiState(
                    added = installed.map { it.toAdded() }.toImmutableList(),
                    // Most people start with their AIOStreams link, so it is the default until one is installed.
                    markAiostreams = form.markAiostreams ?: installed.none { it.isAiostreams },
                    isAdding = form.isAdding,
                    problem = form.problem,
                    wall = posters.toImmutableList(),
                )
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SetupUiState())

    /** The user changed the link: whatever went wrong with the last one no longer applies. */
    fun onLinkChange() {
        if (form.value.problem != null) form.update { it.copy(problem = null) }
    }

    fun onToggleAiostreams() {
        val now = state.value.markAiostreams
        form.update { it.copy(markAiostreams = !now) }
    }

    /** Installs the add-on at [link] as typed or pasted: a manifest URL or its `stremio://` form. */
    fun onAdd(link: String) {
        if (form.value.isAdding) return
        if (link.isBlank()) {
            form.update { it.copy(problem = SetupProblem.EmptyLink) }
            return
        }
        val asAiostreams = state.value.markAiostreams
        form.update { it.copy(isAdding = true, problem = null) }
        viewModelScope.launch {
            when (val outcome = addons.add(link, asAiostreams)) {
                // The add-on may not be in the installed list yet. Once AIOStreams is added the next link is not it,
                // whatever the list says for a moment; otherwise the default (from the list) applies again.
                is Outcome.Success -> form.value = Form(markAiostreams = if (asAiostreams) false else null)
                is Outcome.Failure -> form.update { it.copy(isAdding = false, problem = outcome.error.toProblem()) }
            }
        }
    }
}

private fun Addon.toAdded(): AddedAddon = AddedAddon(key.value, manifest.name, isAiostreams)

/** The wall holds this many posters: three rows of five. */
internal const val WALL_POSTERS = 15

/** The first [WALL_POSTERS] different posters of [posters], in order, the missing ones left out. Pure. */
internal fun wallOf(posters: List<String?>): List<String> = posters.filterNotNull().distinct().take(WALL_POSTERS)
