package codes.afk.velvet.feature.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.AddonRepository
import codes.afk.velvet.core.model.Addon
import codes.afk.velvet.core.model.key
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

/** What the user has done on the screen so far, apart from what is installed. */
private data class Form(
    /** The user's choice; null until they make one, when the default (the first add-on is AIOStreams) applies. */
    val markAiostreams: Boolean? = null,
    val isAdding: Boolean = false,
    val problem: SetupProblem? = null,
)

@HiltViewModel
internal class SetupViewModel @Inject constructor(private val addons: AddonRepository) : ViewModel() {
    private val form = MutableStateFlow(Form())

    val state: StateFlow<SetupUiState> =
        combine(addons.addons, form) { installed, form ->
                SetupUiState(
                    added = installed.map { it.toAdded() }.toImmutableList(),
                    // Most people start with their AIOStreams link, so it is the default until one is installed.
                    markAiostreams = form.markAiostreams ?: installed.none { it.isAiostreams },
                    isAdding = form.isAdding,
                    problem = form.problem,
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
